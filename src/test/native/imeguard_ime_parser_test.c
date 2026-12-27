/*
 * Plain C checks for the Windows CANDIDATELIST decoding used by IME Guard.
 * Build/run with: gradlew.bat --offline --no-daemon nativeLogicTest
 * This tests synthetic Windows structures; it does not invoke a real IME.
 */
#include "imeguard_ime_state.h"

#include <stdio.h>
#include <stdlib.h>
#include <wchar.h>

typedef struct {
    BYTE* data;
    DWORD size;
} TestBuffer;

static int checks = 0;

static void check(int condition, const char* message) {
    checks++;
    if (!condition) {
        fprintf(stderr, "FAILED: %s\n", message);
        exit(1);
    }
}

static DWORD align4(DWORD value) {
    return (value + 3u) & ~3u;
}

static TestBuffer build_candidates(DWORD count, DWORD page_start, DWORD page_size, DWORD selection,
                                   const wchar_t* const* words) {
    TestBuffer result = {NULL, 0};
    DWORD header_bytes = (DWORD)(offsetof(CANDIDATELIST, dwOffset) + count * sizeof(DWORD));
    DWORD cursor = align4(header_bytes);
    DWORD total = cursor;
    for (DWORD i = 0; i < count; i++) {
        DWORD word_bytes = (DWORD)((wcslen(words[i]) + 1) * sizeof(wchar_t));
        total = align4(total + word_bytes);
    }

    BYTE* buffer = (BYTE*)calloc(1, total);
    if (buffer == NULL) {
        fprintf(stderr, "out of memory in test helper\n");
        exit(2);
    }

    CANDIDATELIST* list = (CANDIDATELIST*)buffer;
    list->dwStyle = 0;
    list->dwCount = count;
    list->dwSelection = selection;
    list->dwPageStart = page_start;
    list->dwPageSize = page_size;

    DWORD* offsets = (DWORD*)(buffer + offsetof(CANDIDATELIST, dwOffset));
    for (DWORD i = 0; i < count; i++) {
        offsets[i] = cursor;
        DWORD word_bytes = (DWORD)((wcslen(words[i]) + 1) * sizeof(wchar_t));
        memcpy(buffer + cursor, words[i], word_bytes);
        cursor = align4(cursor + word_bytes);
    }

    result.data = buffer;
    result.size = total;
    return result;
}

static IgImeState parse(const TestBuffer* buffer) {
    IgImeState state;
    memset(&state, 0, sizeof(state));
    ig_parse_candidate_page(buffer->data, buffer->size, &state);
    return state;
}

static void test_valid_page(void) {
    const wchar_t* words[] = {L"alpha", L"bravo", L"charlie", L"delta", L"echo"};
    TestBuffer buffer = build_candidates(5, 1, 2, 2, words);
    IgImeState state = parse(&buffer);

    check(state.candidateCount == 2, "valid page should expose exactly two candidates");
    check(state.pageStart == 1, "valid page should preserve its absolute page start");
    check(state.selectedIndex == 1, "selection should be relative to the candidate page");
    check(wcscmp(state.candidates[0], L"bravo") == 0, "first page candidate should be bravo");
    check(wcscmp(state.candidates[1], L"charlie") == 0, "second page candidate should be charlie");
    free(buffer.data);
}

static void test_zero_page_size_means_all(void) {
    const wchar_t* words[] = {L"one", L"two", L"three"};
    TestBuffer buffer = build_candidates(3, 0, 0, 2, words);
    IgImeState state = parse(&buffer);

    check(state.candidateCount == 3, "zero page size should fall back to all candidates");
    check(state.selectedIndex == 2, "last candidate should be selected");
    check(wcscmp(state.candidates[2], L"three") == 0, "all-candidate fallback should decode the third entry");
    free(buffer.data);
}

static void test_candidate_and_page_limits(void) {
    wchar_t names[20][16];
    const wchar_t* words[20];
    for (int i = 0; i < 20; i++) {
        swprintf(names[i], 16, L"c%d", i);
        words[i] = names[i];
    }
    TestBuffer buffer = build_candidates(20, 0, 0, 15, words);
    IgImeState state = parse(&buffer);

    check(state.candidateCount == IG_MAX_CANDIDATES, "candidate page should be capped to the fixed array");
    check(state.selectedIndex == 15, "selection within the stored prefix should be kept");
    check(wcscmp(state.candidates[0], L"c0") == 0, "first capped candidate should be c0");
    check(wcscmp(state.candidates[15], L"c15") == 0, "last capped candidate should be c15");
    free(buffer.data);

    TestBuffer out_of_stored = build_candidates(20, 0, 100, 19, words);
    IgImeState clamped = parse(&out_of_stored);
    check(clamped.candidateCount == IG_MAX_CANDIDATES, "huge page size should still be capped");
    check(clamped.selectedIndex == 0, "selection outside the stored page should fall back to zero");
    free(out_of_stored.data);
}

static void test_page_start_clamping(void) {
    const wchar_t* words[] = {L"first", L"second", L"third", L"fourth", L"fifth"};
    TestBuffer buffer = build_candidates(5, 1, 0xFFFFFFFFu, 4, words);
    IgImeState state = parse(&buffer);

    check(state.candidateCount == 4, "huge page size should be clamped to remaining candidates");
    check(state.pageStart == 1, "page start should be preserved when within range");
    check(state.selectedIndex == 3, "selection at final candidate should be relative to page start");
    check(wcscmp(state.candidates[0], L"second") == 0, "candidate offsets are indexed by absolute candidate number");
    free(buffer.data);

    TestBuffer beyond = build_candidates(2, 99, 2, 0, words);
    IgImeState none = parse(&beyond);
    check(none.candidateCount == 0, "page start beyond the total should produce no candidates");
    check(none.pageStart == 2, "page start beyond total should be clamped to the list count");
    check(none.selectedIndex == 0, "no candidates means fallback selection zero");
    free(beyond.data);
}

static void test_short_buffers_are_rejected(void) {
    const wchar_t* words[] = {L"abc", L"def"};
    TestBuffer buffer = build_candidates(2, 0, 2, 0, words);

    IgImeState state;
    memset(&state, 0, sizeof(state));
    ig_parse_candidate_page(NULL, 0, &state);
    check(state.candidateCount == 0, "null candidate buffer should be rejected");

    ig_parse_candidate_page(buffer.data, (DWORD)(offsetof(CANDIDATELIST, dwOffset) - 1), &state);
    check(state.candidateCount == 0, "buffer shorter than the fixed header should be rejected");

    /* The fixed list header claims two entries but the first offset is truncated. */
    ig_parse_candidate_page(buffer.data, (DWORD)(offsetof(CANDIDATELIST, dwOffset) + sizeof(DWORD)), &state);
    check(state.candidateCount == 0, "truncated offset table should produce no candidates");

    free(buffer.data);
}

static void test_bad_candidate_offsets_stop_safely(void) {
    const wchar_t* words[] = {L"safe", L"ignored"};
    TestBuffer buffer = build_candidates(2, 0, 2, 0, words);
    DWORD* offsets = (DWORD*)(buffer.data + offsetof(CANDIDATELIST, dwOffset));

    offsets[0] = buffer.size + 100;
    IgImeState first = parse(&buffer);
    check(first.candidateCount == 0, "candidate offset past the end should be rejected");
    check(first.selectedIndex == 0, "rejected candidates should not leave a selection");

    offsets[0] = buffer.size - 1;
    IgImeState tail = parse(&buffer);
    check(tail.candidateCount == 0, "candidate offset with less than one wchar left should be rejected");
    free(buffer.data);

    TestBuffer partial = build_candidates(2, 0, 2, 1, words);
    DWORD* partial_offsets = (DWORD*)(partial.data + offsetof(CANDIDATELIST, dwOffset));
    partial_offsets[1] = partial.size + 1;
    IgImeState partial_state = parse(&partial);
    check(partial_state.candidateCount == 1, "valid prefix should remain usable when a later candidate is invalid");
    check(wcscmp(partial_state.candidates[0], L"safe") == 0, "valid prefix candidate should decode correctly");
    check(partial_state.selectedIndex == 0, "selection pointing at a rejected entry falls back to zero");
    free(partial.data);
}

static void test_unterminated_candidate_is_bounded(void) {
    /* Exactly one wchar of candidate text, no NUL terminator inside the buffer. */
    BYTE small[offsetof(CANDIDATELIST, dwOffset) + sizeof(DWORD) + sizeof(wchar_t)];
    memset(small, 0, sizeof(small));
    CANDIDATELIST* list = (CANDIDATELIST*)small;
    list->dwCount = 1;
    list->dwSelection = 0;
    list->dwPageStart = 0;
    list->dwPageSize = 1;
    DWORD* offset = (DWORD*)(small + offsetof(CANDIDATELIST, dwOffset));
    DWORD candidate_offset = (DWORD)(offsetof(CANDIDATELIST, dwOffset) + sizeof(DWORD));
    *offset = candidate_offset;
    wchar_t letter = L'A';
    memcpy(small + candidate_offset, &letter, sizeof(letter));

    IgImeState state;
    memset(&state, 0, sizeof(state));
    ig_parse_candidate_page(small, (DWORD)sizeof(small), &state);
    check(state.candidateCount == 1, "an unterminated single-wchar candidate should be accepted bounded");
    check(wcscmp(state.candidates[0], L"A") == 0, "bounded candidate should be copied and NUL-terminated");
}

static void test_overlong_candidate_is_truncated(void) {
    wchar_t long_word[96];
    for (int i = 0; i < 95; i++) {
        long_word[i] = L'x';
    }
    long_word[95] = L'\0';
    const wchar_t* words[] = {long_word};
    TestBuffer buffer = build_candidates(1, 0, 1, 0, words);
    IgImeState state = parse(&buffer);

    check(state.candidateCount == 1, "an overlong candidate should still be present");
    check(wcslen(state.candidates[0]) == IG_MAX_CANDIDATE_CHARS - 1,
          "an overlong candidate should be truncated to the fixed buffer capacity");
    check(state.candidates[0][IG_MAX_CANDIDATE_CHARS - 1] == L'\0', "truncated candidate must be NUL-terminated");
    free(buffer.data);
}

static void test_parser_resets_old_fields(void) {
    IgImeState state;
    memset(&state, 0, sizeof(state));
    state.candidateCount = 12;
    state.selectedIndex = 7;
    state.pageStart = 5;
    wcscpy(state.candidates[0], L"stale");

    const wchar_t* words[] = {L"fresh"};
    TestBuffer buffer = build_candidates(1, 0, 1, 0, words);
    ig_parse_candidate_page(buffer.data, buffer.size, &state);

    check(state.candidateCount == 1, "parser should replace the previous candidate count");
    check(state.selectedIndex == 0, "parser should replace the previous selection");
    check(state.pageStart == 0, "parser should replace the previous page start");
    check(wcscmp(state.candidates[0], L"fresh") == 0, "parser should replace the previous candidate text");
    free(buffer.data);
}

int main(void) {
    test_valid_page();
    test_zero_page_size_means_all();
    test_candidate_and_page_limits();
    test_page_start_clamping();
    test_short_buffers_are_rejected();
    test_bad_candidate_offsets_stop_safely();
    test_unterminated_candidate_is_bounded();
    test_overlong_candidate_is_truncated();
    test_parser_resets_old_fields();
    printf("IME Guard native candidate parser tests: %d checks passed.\n", checks);
    return 0;
}
