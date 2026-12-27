/*
 * Shared IME snapshot and candidate-list decoding for IME Guard's native bridge.
 *
 * Kept in a header without JNI dependencies so the tricky Windows structure
 * layout and buffer validation can be compiled and exercised by a plain C test
 * executable as well as by the real DLL.
 */
#ifndef IMEGUARD_IME_STATE_H
#define IMEGUARD_IME_STATE_H

#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#include <windows.h>
#include <imm.h>

#include <stddef.h>
#include <string.h>
#include <wchar.h>

#define IG_MAX_PREEDIT 256
#define IG_MAX_CANDIDATES 16
#define IG_MAX_CANDIDATE_CHARS 64

typedef struct {
    int composing;
    wchar_t preedit[IG_MAX_PREEDIT];
    int cursor;
    int candidateCount;
    wchar_t candidates[IG_MAX_CANDIDATES][IG_MAX_CANDIDATE_CHARS];
    int selectedIndex;
    int pageStart;
} IgImeState;

static void ig_copy_wstring(wchar_t* dst, int dst_capacity, const wchar_t* src, int src_chars) {
    if (dst_capacity <= 0) {
        return;
    }
    if (src == NULL || src_chars <= 0) {
        dst[0] = L'\0';
        return;
    }
    if (src_chars >= dst_capacity) {
        src_chars = dst_capacity - 1;
    }
    memcpy(dst, src, (size_t)src_chars * sizeof(wchar_t));
    dst[src_chars] = L'\0';
}

static int ig_bounded_wcslen(const wchar_t* text, int max_chars) {
    int length = 0;
    while (length < max_chars && text[length] != L'\0') {
        length++;
    }
    return length;
}

/*
 * Decode the candidate page from a raw ImmGetCandidateListW buffer. The
 * structure's offsets are byte offsets relative to the start of the buffer.
 * Every offset and count is validated before use because a buggy IME or a
 * short buffer must never make the game read outside the allocated block.
 */
static void ig_parse_candidate_page(const BYTE* buffer, DWORD buffer_bytes, IgImeState* state) {
    if (state == NULL) {
        return;
    }
    state->candidateCount = 0;
    state->selectedIndex = 0;
    state->pageStart = 0;
    if (buffer == NULL || buffer_bytes < offsetof(CANDIDATELIST, dwOffset)) {
        return;
    }

    const CANDIDATELIST* list = (const CANDIDATELIST*)buffer;
    DWORD total = list->dwCount;
    DWORD page_start = list->dwPageStart;
    DWORD page_size = list->dwPageSize;

    if (page_start > total) {
        page_start = total;
    }
    if (page_size == 0) {
        page_size = total;
    }
    if (page_size > total - page_start) {
        page_size = total - page_start;
    }
    if (page_size > IG_MAX_CANDIDATES) {
        page_size = IG_MAX_CANDIDATES;
    }

    const BYTE* offsets_bytes = buffer + offsetof(CANDIDATELIST, dwOffset);
    int stored = 0;
    for (DWORD i = 0; i < page_size; i++) {
        DWORD absolute_index = page_start + i;
        if (absolute_index >= total) {
            break;
        }
        size_t offsets_end = (size_t)offsetof(CANDIDATELIST, dwOffset)
                + ((size_t)absolute_index + 1) * sizeof(DWORD);
        if (offsets_end > buffer_bytes) {
            break;
        }
        DWORD offset;
        memcpy(&offset, offsets_bytes + (size_t)absolute_index * sizeof(DWORD), sizeof(offset));
        if ((size_t)offset >= buffer_bytes) {
            break;
        }
        int remaining_chars = (int)(((size_t)buffer_bytes - offset) / sizeof(wchar_t));
        if (remaining_chars <= 0) {
            break;
        }
        const wchar_t* candidate = (const wchar_t*)(buffer + offset);
        int chars = ig_bounded_wcslen(candidate, remaining_chars);
        if (chars <= 0) {
            continue;
        }
        ig_copy_wstring(state->candidates[stored], IG_MAX_CANDIDATE_CHARS, candidate, chars);
        stored++;
    }

    state->candidateCount = stored;
    state->pageStart = (int)page_start;
    if (list->dwSelection >= page_start && list->dwSelection < page_start + (DWORD)stored) {
        state->selectedIndex = (int)(list->dwSelection - page_start);
    }
}

#endif
