/*
 * IME Guard - Windows x64 native bridge.
 *
 * This file is intentionally small and dependency-free: it observes the
 * Microsoft Pinyin IMM messages of the GLFW window, mirrors the current
 * composition and candidate page into a tiny snapshot, and allows the Java
 * side to turn the window's IME context off while the player is not typing.
 *
 * The mod draws the composition/candidate UI itself, so the normal IME
 * windows are hidden for this HWND. Pinyin conversion and commit handling
 * remain entirely inside Windows' Microsoft Pinyin implementation.
 */

#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <imm.h>
#include <jni.h>
#include "imeguard_ime_state.h"

#include <stdarg.h>
#include <stddef.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#ifndef ISC_SHOWUICOMPOSITIONWINDOW
#define ISC_SHOWUICOMPOSITIONWINDOW 0x80000000u
#endif
#ifndef ISC_SHOWUICANDIDATEWINDOW
#define ISC_SHOWUICANDIDATEWINDOW 0x00000001u
#endif
#ifndef IME_CMODE_LANGUAGE
#define IME_CMODE_LANGUAGE 0x00000003u
#endif
#ifndef IME_CMODE_NATIVE
#define IME_CMODE_NATIVE 0x00000001u
#endif

static CRITICAL_SECTION g_lock;
static int g_lock_ready = 0;

static volatile HWND g_hwnd = NULL;
static volatile WNDPROC g_original_wnd_proc = NULL;
static volatile HIMC g_saved_himc = NULL;
static volatile int g_attached = 0;
static volatile int g_text_input_active = 0;
static volatile int g_candidate_horizontal = 0;
static HHOOK g_keyboard_hook = NULL;
static volatile int g_swallow_keyup[4] = {0, 0, 0, 0};

static IgImeState g_state;
static LONG64 g_revision = 0;
static char g_last_error[512] = "";

static LRESULT CALLBACK ig_wnd_proc(HWND hwnd, UINT msg, WPARAM wParam, LPARAM lParam);
static LRESULT CALLBACK ig_keyboard_proc(int nCode, WPARAM wParam, LPARAM lParam);

static void ig_set_error(const char* format, ...) {
    va_list args;
    va_start(args, format);
    vsnprintf(g_last_error, sizeof(g_last_error), format, args);
    va_end(args);
    g_last_error[sizeof(g_last_error) - 1] = '\0';
}

static void ig_clear_error(void) {
    g_last_error[0] = '\0';
}

static void ig_bump_locked(void) {
    g_revision++;
}

static void ig_reset_state_locked(int composing) {
    memset(&g_state, 0, sizeof(g_state));
    g_state.composing = composing;
    ig_bump_locked();
}

static void ig_clear_candidates_locked(void) {
    g_state.candidateCount = 0;
    g_state.selectedIndex = 0;
    g_state.pageStart = 0;
    ig_bump_locked();
}

static void ig_get_himc_state(HIMC himc, IgImeState* state) {
    state->composing = 1;
    state->preedit[0] = L'\0';
    state->cursor = 0;
    state->candidateCount = 0;
    state->selectedIndex = 0;
    state->pageStart = 0;

    if (himc == NULL) {
        return;
    }

    LONG byte_size = ImmGetCompositionStringW(himc, GCS_COMPSTR, NULL, 0);
    if (byte_size > 0) {
        int chars = (int)(byte_size / (LONG)sizeof(wchar_t));
        if (chars > IG_MAX_PREEDIT - 1) {
            chars = IG_MAX_PREEDIT - 1;
        }
        LONG copied = ImmGetCompositionStringW(himc, GCS_COMPSTR, state->preedit, chars * (LONG)sizeof(wchar_t));
        if (copied < 0) {
            state->preedit[0] = L'\0';
        } else {
            int copied_chars = (int)(copied / (LONG)sizeof(wchar_t));
            if (copied_chars > chars) {
                copied_chars = chars;
            }
            state->preedit[copied_chars] = L'\0';
        }
    }

    int preedit_length = (int)wcslen(state->preedit);
    LONG cursor_result = ImmGetCompositionStringW(himc, GCS_CURSORPOS, NULL, 0);
    if (cursor_result < 0) {
        state->cursor = preedit_length;
    } else {
        int cursor = (int)(cursor_result & 0xFFFF);
        if (cursor < 0) {
            cursor = 0;
        }
        if (cursor > preedit_length) {
            cursor = preedit_length;
        }
        state->cursor = cursor;
    }

    DWORD byte_count = ImmGetCandidateListW(himc, 0, NULL, 0);
    if (byte_count == 0) {
        return;
    }

    BYTE* buffer = (BYTE*)malloc(byte_count);
    if (buffer == NULL) {
        return;
    }
    DWORD copied_bytes = ImmGetCandidateListW(himc, 0, (LPCANDIDATELIST)buffer, byte_count);
    ig_parse_candidate_page(buffer, copied_bytes, state);
    free(buffer);
}

static void ig_update_composition(HWND hwnd) {
    if (!g_attached) {
        return;
    }
    HIMC himc = ImmGetContext(hwnd);
    if (himc == NULL) {
        return;
    }

    IgImeState next;
    EnterCriticalSection(&g_lock);
    next = g_state;
    LeaveCriticalSection(&g_lock);

    ig_get_himc_state(himc, &next);
    ImmReleaseContext(hwnd, himc);

    EnterCriticalSection(&g_lock);
    g_state = next;
    ig_bump_locked();
    LeaveCriticalSection(&g_lock);
}

static void ig_update_candidates(HWND hwnd) {
    if (!g_attached) {
        return;
    }
    HIMC himc = ImmGetContext(hwnd);
    if (himc == NULL) {
        return;
    }

    IgImeState next;
    EnterCriticalSection(&g_lock);
    next = g_state;
    LeaveCriticalSection(&g_lock);

    /* Keep the existing preedit; only re-read the candidate page. */
    IgImeState candidate_state;
    memcpy(&candidate_state, &next, sizeof(candidate_state));
    candidate_state.candidateCount = 0;
    candidate_state.selectedIndex = 0;
    candidate_state.pageStart = 0;
    /* ig_get_himc_state also refreshes preedit and cursor. */
    ig_get_himc_state(himc, &candidate_state);
    ImmReleaseContext(hwnd, himc);

    EnterCriticalSection(&g_lock);
    g_state = candidate_state;
    ig_bump_locked();
    LeaveCriticalSection(&g_lock);
}

static int ig_should_have_keyboard_hook(void) {
    if (!g_attached || !g_text_input_active || !g_candidate_horizontal) {
        return 0;
    }
    EnterCriticalSection(&g_lock);
    int composing = g_state.composing;
    LeaveCriticalSection(&g_lock);
    return composing;
}

static void ig_update_keyboard_hook(void) {
    int want = ig_should_have_keyboard_hook();
    if (want && g_keyboard_hook == NULL) {
        HMODULE module = NULL;
        if (!GetModuleHandleExW(
                    GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS | GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT,
                    (LPCWSTR)(const void*)&g_attached, &module)) {
            ig_set_error("GetModuleHandleExW failed for the IME Guard keyboard hook (Windows error %lu)",
                    (unsigned long)GetLastError());
            return;
        }
        HHOOK hook = SetWindowsHookExW(WH_KEYBOARD_LL, ig_keyboard_proc, module, 0);
        if (hook == NULL) {
            ig_set_error("SetWindowsHookExW(WH_KEYBOARD_LL) failed (Windows error %lu)",
                    (unsigned long)GetLastError());
            return;
        }
        g_keyboard_hook = hook;
        for (int i = 0; i < 4; i++) {
            g_swallow_keyup[i] = 0;
        }
    } else if (!want && g_keyboard_hook != NULL) {
        UnhookWindowsHookEx(g_keyboard_hook);
        g_keyboard_hook = NULL;
        for (int i = 0; i < 4; i++) {
            g_swallow_keyup[i] = 0;
        }
    }
}

static int ig_arrow_remap_available(void) {
    if (!g_attached || !g_text_input_active || !g_candidate_horizontal) {
        return 0;
    }
    if (GetForegroundWindow() != g_hwnd) {
        return 0;
    }
    EnterCriticalSection(&g_lock);
    int available = g_state.composing && g_state.candidateCount > 0;
    LeaveCriticalSection(&g_lock);
    return available;
}

static int ig_modifier_pressed(void) {
    static const int modifiers[] = {VK_CONTROL, VK_MENU, VK_SHIFT, VK_LWIN, VK_RWIN};
    for (int i = 0; i < (int)(sizeof(modifiers) / sizeof(modifiers[0])); i++) {
        if ((GetAsyncKeyState(modifiers[i]) & 0x8000) != 0) {
            return 1;
        }
    }
    return 0;
}

static void ig_send_arrow_tap(WORD vk) {
    INPUT inputs[2];
    memset(inputs, 0, sizeof(inputs));
    for (int i = 0; i < 2; i++) {
        inputs[i].type = INPUT_KEYBOARD;
        inputs[i].ki.wVk = vk;
        inputs[i].ki.wScan = (WORD)MapVirtualKeyW(vk, MAPVK_VK_TO_VSC);
        inputs[i].ki.dwFlags = KEYEVENTF_EXTENDEDKEY | (i == 1 ? KEYEVENTF_KEYUP : 0);
        inputs[i].ki.dwExtraInfo = (ULONG_PTR)0x494D4547;
    }
    if (SendInput(2, inputs, sizeof(INPUT)) != 2) {
        ig_set_error("SendInput for remapped candidate arrow failed (Windows error %lu)",
                (unsigned long)GetLastError());
    }
}

/*
 * WH_KEYBOARD_LL hook, installed only while LEFT_RIGHT remapping is enabled
 * and an IME composition with visible candidates exists. In that tiny window:
 *   physical Left/Right -> injected Up/Down (previous/next candidate)
 *   physical Up/Down    -> swallowed so only the configured pair is active
 * Modified chords and injected events pass through untouched. The hook is
 * removed as soon as composition ends, text input is left, or the config is
 * changed back to UP_DOWN.
 */
static LRESULT CALLBACK ig_keyboard_proc(int nCode, WPARAM wParam, LPARAM lParam) {
    if (nCode != HC_ACTION || !g_candidate_horizontal) {
        return CallNextHookEx(NULL, nCode, wParam, lParam);
    }
    const KBDLLHOOKSTRUCT* kb = (const KBDLLHOOKSTRUCT*)lParam;
    if (kb == NULL || (kb->flags & LLKHF_INJECTED) != 0) {
        return CallNextHookEx(NULL, nCode, wParam, lParam);
    }
    if (!g_attached || !g_text_input_active || GetForegroundWindow() != g_hwnd) {
        return CallNextHookEx(NULL, nCode, wParam, lParam);
    }
    DWORD vk = kb->vkCode;
    if (vk < VK_LEFT || vk > VK_DOWN) {
        return CallNextHookEx(NULL, nCode, wParam, lParam);
    }
    BOOL isDown = (wParam == WM_KEYDOWN || wParam == WM_SYSKEYDOWN);
    BOOL isUp = (wParam == WM_KEYUP || wParam == WM_SYSKEYUP);
    if (!isDown && !isUp) {
        return CallNextHookEx(NULL, nCode, wParam, lParam);
    }
    int index = (int)(vk - VK_LEFT);
    if (isUp) {
        if (g_swallow_keyup[index]) {
            g_swallow_keyup[index] = 0;
            return 1;
        }
        return CallNextHookEx(NULL, nCode, wParam, lParam);
    }
    if (!ig_arrow_remap_available() || ig_modifier_pressed()) {
        return CallNextHookEx(NULL, nCode, wParam, lParam);
    }
    if (vk == VK_LEFT || vk == VK_RIGHT) {
        g_swallow_keyup[index] = 1;
        ig_send_arrow_tap(vk == VK_LEFT ? VK_UP : VK_DOWN);
        return 1;
    }
    /* Physical Up/Down are hidden while horizontal navigation is selected. */
    g_swallow_keyup[index] = 1;
    return 1;
}

static LRESULT CALLBACK ig_wnd_proc(HWND hwnd, UINT msg, WPARAM wParam, LPARAM lParam) {
    WNDPROC original = g_original_wnd_proc;
    if (!g_attached || original == NULL) {
        return DefWindowProcW(hwnd, msg, wParam, lParam);
    }

    switch (msg) {
        case WM_IME_SETCONTEXT: {
            if (g_text_input_active) {
                lParam &= ~(LPARAM)(ISC_SHOWUICOMPOSITIONWINDOW | ISC_SHOWUICANDIDATEWINDOW);
            }
            return CallWindowProcW(original, hwnd, msg, wParam, lParam);
        }
        case WM_IME_STARTCOMPOSITION: {
            EnterCriticalSection(&g_lock);
            ig_reset_state_locked(1);
            LeaveCriticalSection(&g_lock);
            ig_update_keyboard_hook();
            /* We draw both preedit and candidates in Minecraft. */
            return 0;
        }
        case WM_IME_COMPOSITION: {
            if ((lParam & GCS_RESULTSTR) != 0) {
                EnterCriticalSection(&g_lock);
                ig_reset_state_locked(0);
                LeaveCriticalSection(&g_lock);
                ig_update_keyboard_hook();
                /* Let the committed string continue to GLFW/WM_CHAR. */
                return CallWindowProcW(original, hwnd, msg, wParam, lParam);
            }
            if ((lParam & (GCS_COMPSTR | GCS_CURSORPOS)) != 0) {
                ig_update_composition(hwnd);
            }
            return 0;
        }
        case WM_IME_ENDCOMPOSITION: {
            EnterCriticalSection(&g_lock);
            ig_reset_state_locked(0);
            LeaveCriticalSection(&g_lock);
            ig_update_keyboard_hook();
            return CallWindowProcW(original, hwnd, msg, wParam, lParam);
        }
        case WM_IME_NOTIFY: {
            switch (wParam) {
                case IMN_OPENCANDIDATE:
                case IMN_CHANGECANDIDATE:
                    ig_update_candidates(hwnd);
                    break;
                case IMN_CLOSECANDIDATE:
                    EnterCriticalSection(&g_lock);
                    ig_clear_candidates_locked();
                    LeaveCriticalSection(&g_lock);
                    break;
                default:
                    break;
            }
            return CallWindowProcW(original, hwnd, msg, wParam, lParam);
        }
        case WM_KILLFOCUS: {
            if (g_text_input_active) {
                HIMC himc = ImmGetContext(hwnd);
                if (himc != NULL) {
                    ImmNotifyIME(himc, NI_COMPOSITIONSTR, CPS_CANCEL, 0);
                    ImmReleaseContext(hwnd, himc);
                }
                EnterCriticalSection(&g_lock);
                ig_reset_state_locked(0);
                LeaveCriticalSection(&g_lock);
                ig_update_keyboard_hook();
            }
            return CallWindowProcW(original, hwnd, msg, wParam, lParam);
        }
        default:
            return CallWindowProcW(original, hwnd, msg, wParam, lParam);
    }
}

static void ig_set_chinese_conversion_mode(HWND hwnd) {
    HIMC himc = ImmGetContext(hwnd);
    if (himc == NULL) {
        return;
    }
    DWORD conversion = 0;
    DWORD sentence = 0;
    if (ImmGetConversionStatus(himc, &conversion, &sentence)) {
        conversion = (conversion & ~((DWORD)IME_CMODE_LANGUAGE)) | IME_CMODE_NATIVE;
        ImmSetConversionStatus(himc, conversion, sentence);
    }
    ImmReleaseContext(hwnd, himc);
}

JNIEXPORT jboolean JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeAttach(JNIEnv* env, jclass cls, jlong hwnd_value) {
    (void)env;
    (void)cls;
    ig_clear_error();

    if (!g_lock_ready) {
        ig_set_error("Native IME bridge lock is not initialized");
        return JNI_FALSE;
    }

    EnterCriticalSection(&g_lock);
    int already_attached = g_attached;
    HWND existing = g_hwnd;
    LeaveCriticalSection(&g_lock);

    if (already_attached) {
        return (HWND)(intptr_t)hwnd_value == existing ? JNI_TRUE : JNI_FALSE;
    }

    HWND hwnd = (HWND)(intptr_t)hwnd_value;
    if (hwnd == NULL || !IsWindow(hwnd)) {
        ig_set_error("Invalid Minecraft window handle");
        return JNI_FALSE;
    }

    HIMC probe = ImmGetContext(hwnd);
    if (probe == NULL) {
        ig_set_error("The game window has no Windows IME context. Select Microsoft Pinyin and restart Minecraft.");
        return JNI_FALSE;
    }
    ImmReleaseContext(hwnd, probe);

    SetLastError(0);
    LONG_PTR previous = SetWindowLongPtrW(hwnd, GWLP_WNDPROC, (LONG_PTR)ig_wnd_proc);
    if (previous == 0) {
        DWORD code = GetLastError();
        if (code != 0) {
            ig_set_error("SetWindowLongPtrW(GWLP_WNDPROC) failed (Windows error %lu)", (unsigned long)code);
            return JNI_FALSE;
        }
        ig_set_error("SetWindowLongPtrW(GWLP_WNDPROC) returned no previous window procedure");
        return JNI_FALSE;
    }

    /* This both retrieves the original context and takes the IME out of gameplay. */
    HIMC original_context = ImmAssociateContext(hwnd, NULL);
    if (original_context == NULL) {
        SetWindowLongPtrW(hwnd, GWLP_WNDPROC, previous);
        ig_set_error("Windows did not return an IME context for the game window");
        return JNI_FALSE;
    }

    EnterCriticalSection(&g_lock);
    g_hwnd = hwnd;
    g_original_wnd_proc = (WNDPROC)previous;
    g_saved_himc = original_context;
    g_attached = 1;
    g_text_input_active = 0;
    ig_reset_state_locked(0);
    LeaveCriticalSection(&g_lock);

    return JNI_TRUE;
}

JNIEXPORT void JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeDetach(JNIEnv* env, jclass cls) {
    (void)env;
    (void)cls;

    HWND hwnd = g_hwnd;
    int was_attached = g_attached;
    int was_active = g_text_input_active;
    WNDPROC original = g_original_wnd_proc;

    g_text_input_active = 0;
    g_attached = 0;
    ig_update_keyboard_hook();

    if (was_attached) {
        if (hwnd != NULL && IsWindow(hwnd)) {
            if (was_active) {
                HIMC himc = ImmGetContext(hwnd);
                if (himc != NULL) {
                    ImmNotifyIME(himc, NI_COMPOSITIONSTR, CPS_CANCEL, 0);
                    ImmReleaseContext(hwnd, himc);
                }
            }
            HIMC saved = g_saved_himc;
            if (saved != NULL) {
                ImmAssociateContext(hwnd, saved);
            }
            if ((WNDPROC)GetWindowLongPtrW(hwnd, GWLP_WNDPROC) == ig_wnd_proc && original != NULL) {
                SetWindowLongPtrW(hwnd, GWLP_WNDPROC, (LONG_PTR)original);
            }
        }
    }

    EnterCriticalSection(&g_lock);
    g_hwnd = NULL;
    g_original_wnd_proc = NULL;
    g_saved_himc = NULL;
    ig_reset_state_locked(0);
    LeaveCriticalSection(&g_lock);
}

JNIEXPORT jboolean JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeSetTextInputActive(JNIEnv* env, jclass cls, jboolean active) {
    (void)env;
    (void)cls;
    ig_clear_error();

    if (!g_attached) {
        ig_set_error("IME bridge is not attached");
        return JNI_FALSE;
    }

    HWND hwnd = g_hwnd;
    HIMC saved = g_saved_himc;

    if (active && !g_text_input_active) {
        EnterCriticalSection(&g_lock);
        ig_reset_state_locked(0);
        LeaveCriticalSection(&g_lock);

        /* Set the flag first: restoring the context may synchronously notify the hook. */
        g_text_input_active = 1;
        // The return value is the PREVIOUS context (NULL while disabled), so a
        // NULL return here is expected. Verify the association with a probe.
        ImmAssociateContext(hwnd, saved);
        HIMC probe = ImmGetContext(hwnd);
        if (probe == NULL) {
            ig_set_error("Failed to restore the IME context (Windows error %lu)", (unsigned long)GetLastError());
            g_text_input_active = 0;
            return JNI_FALSE;
        }
        ImmReleaseContext(hwnd, probe);
        ig_set_chinese_conversion_mode(hwnd);
    } else if (!active && g_text_input_active) {
        g_text_input_active = 0;
        HIMC himc = ImmGetContext(hwnd);
        if (himc != NULL) {
            ImmNotifyIME(himc, NI_COMPOSITIONSTR, CPS_CANCEL, 0);
            ImmReleaseContext(hwnd, himc);
        }
        ImmAssociateContext(hwnd, NULL);
        EnterCriticalSection(&g_lock);
        ig_reset_state_locked(0);
        LeaveCriticalSection(&g_lock);
        ig_update_keyboard_hook();
    }

    return JNI_TRUE;
}

JNIEXPORT jlong JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeGetRevision(JNIEnv* env, jclass cls) {
    (void)env;
    (void)cls;
    EnterCriticalSection(&g_lock);
    jlong value = (jlong)g_revision;
    LeaveCriticalSection(&g_lock);
    return value;
}

JNIEXPORT jboolean JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeIsComposing(JNIEnv* env, jclass cls) {
    (void)env;
    (void)cls;
    EnterCriticalSection(&g_lock);
    jboolean value = g_state.composing != 0 ? JNI_TRUE : JNI_FALSE;
    LeaveCriticalSection(&g_lock);
    return value;
}

static jstring ig_new_java_string(JNIEnv* env, const wchar_t* text) {
    int length = (int)wcslen(text);
    return (*env)->NewString(env, (const jchar*)text, length);
}

JNIEXPORT jstring JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeGetPreedit(JNIEnv* env, jclass cls) {
    (void)cls;
    wchar_t copy[IG_MAX_PREEDIT];
    EnterCriticalSection(&g_lock);
    memcpy(copy, g_state.preedit, sizeof(copy));
    LeaveCriticalSection(&g_lock);
    return ig_new_java_string(env, copy);
}

JNIEXPORT jint JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeGetCursor(JNIEnv* env, jclass cls) {
    (void)env;
    (void)cls;
    EnterCriticalSection(&g_lock);
    jint value = g_state.cursor;
    LeaveCriticalSection(&g_lock);
    return value;
}

JNIEXPORT jobjectArray JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeGetCandidates(JNIEnv* env, jclass cls) {
    (void)cls;

    wchar_t candidates[IG_MAX_CANDIDATES][IG_MAX_CANDIDATE_CHARS];
    int count;
    EnterCriticalSection(&g_lock);
    count = g_state.candidateCount;
    if (count < 0) {
        count = 0;
    }
    if (count > IG_MAX_CANDIDATES) {
        count = IG_MAX_CANDIDATES;
    }
    memcpy(candidates, g_state.candidates, sizeof(candidates));
    LeaveCriticalSection(&g_lock);

    jclass string_class = (*env)->FindClass(env, "java/lang/String");
    if (string_class == NULL) {
        return NULL;
    }
    jobjectArray array = (*env)->NewObjectArray(env, count, string_class, NULL);
    if (array == NULL) {
        return NULL;
    }
    for (int i = 0; i < count; i++) {
        jstring item = ig_new_java_string(env, candidates[i]);
        if (item == NULL) {
            return NULL;
        }
        (*env)->SetObjectArrayElement(env, array, i, item);
        (*env)->DeleteLocalRef(env, item);
    }
    return array;
}

JNIEXPORT jint JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeGetSelectedIndex(JNIEnv* env, jclass cls) {
    (void)env;
    (void)cls;
    EnterCriticalSection(&g_lock);
    jint value = g_state.selectedIndex;
    LeaveCriticalSection(&g_lock);
    return value;
}

/*
 * Read the current Microsoft Pinyin conversion mode for the indicator badge.
 * 1 = native/Chinese mode (IME_CMODE_NATIVE), 0 = alphanumeric/English mode,
 * -1 = no active text-input context or the status could not be read.
 */
JNIEXPORT jint JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeGetConversionMode(JNIEnv* env, jclass cls) {
    (void)env;
    (void)cls;
    if (!g_attached || !g_text_input_active) {
        return -1;
    }
    HWND hwnd = g_hwnd;
    if (hwnd == NULL) {
        return -1;
    }
    HIMC himc = ImmGetContext(hwnd);
    if (himc == NULL) {
        return -1;
    }
    DWORD conversion = 0;
    DWORD sentence = 0;
    BOOL ok = ImmGetConversionStatus(himc, &conversion, &sentence);
    ImmReleaseContext(hwnd, himc);
    if (!ok) {
        return -1;
    }
    return (conversion & (DWORD)IME_CMODE_NATIVE) != 0 ? 1 : 0;
}

/*
 * Caps Lock toggle state (the low bit of GetKeyState is the light state, not
 * the key-down bit). Read on the Minecraft render thread, which has the input
 * queue, once per frame only while a text target and a mode badge are drawn.
 */
JNIEXPORT jboolean JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeIsCapsLockOn(JNIEnv* env, jclass cls) {
    (void)env;
    (void)cls;
    return (GetKeyState(VK_CAPITAL) & 0x0001) != 0 ? JNI_TRUE : JNI_FALSE;
}

/*
 * Called by Java whenever the candidateNavigation config value changes.
 * true installs/arms horizontal selection (Left/Right -> previous/next);
 * false restores Microsoft Pinyin's native Up/Down selection.
 */
JNIEXPORT jboolean JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeSetCandidateNavigation(JNIEnv* env, jclass cls, jboolean horizontal) {
    (void)env;
    (void)cls;
    g_candidate_horizontal = horizontal ? 1 : 0;
    ig_update_keyboard_hook();
    return (g_keyboard_hook != NULL || !ig_should_have_keyboard_hook()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL Java_com_imeguard_nativebridge_WindowsImeNative_nativeGetLastError(JNIEnv* env, jclass cls) {
    (void)cls;
    wchar_t wide[512];
    int length = MultiByteToWideChar(CP_UTF8, 0, g_last_error, -1, wide, 511);
    if (length < 0) {
        length = 0;
    }
    return (*env)->NewString(env, (const jchar*)wide, length > 0 ? length - 1 : 0);
}

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* reserved) {
    (void)vm;
    (void)reserved;
    if (!g_lock_ready) {
        InitializeCriticalSection(&g_lock);
        g_lock_ready = 1;
    }
    memset(&g_state, 0, sizeof(g_state));
    return JNI_VERSION_1_8;
}

JNIEXPORT void JNICALL JNI_OnUnload(JavaVM* vm, void* reserved) {
    (void)vm;
    (void)reserved;
    if (g_attached) {
        Java_com_imeguard_nativebridge_WindowsImeNative_nativeDetach(NULL, NULL);
    }
}
