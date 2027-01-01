/* Calculadora do X-OS para o Windows virtual. Uma janela, sem nada além da biblioteca do Windows. */
#define UNICODE
#define _UNICODE
#include <windows.h>
#include <stdio.h>
#include <stdlib.h>
#include <wchar.h>

#define LARG 78
#define ALT 54
#define TOPO 86
#define VISOR 1

static const wchar_t *TECLAS[5][4] = {
    {L"C", L"\u2190", L"%", L"\u00F7"}, {L"7", L"8", L"9", L"\u00D7"}, {L"4", L"5", L"6", L"\u2212"},
    {L"1", L"2", L"3", L"+"}, {L"\u00B1", L"0", L",", L"="}};
static const wchar_t CODIGOS[] = L"C\b%/789*456-123+~0,=";

static HWND visor;
static wchar_t texto[40] = L"0";
static double guardado;
static wchar_t conta;       /* operação esperando o segundo número */
static BOOL novo = TRUE;    /* o próximo dígito começa um número */
static BOOL erro;

static double valor(void) {
    wchar_t t[40];
    lstrcpynW(t, texto, 40);
    for (wchar_t *p = t; *p; p++) if (*p == L',') *p = L'.';
    return wcstod(t, NULL);
}

static void mostrar(double v) {
    char t[40];
    sprintf(t, "%.12g", v);
    for (int i = 0; ; i++) { texto[i] = t[i] == '.' ? L',' : (wchar_t)(unsigned char)t[i]; if (!t[i]) break; }
}

static void limpar(void) { lstrcpyW(texto, L"0"); guardado = 0; conta = 0; novo = TRUE; erro = FALSE; }

static void fechar(void) {
    double b = valor(), r = b;
    if (conta == L'+') r = guardado + b;
    else if (conta == L'-') r = guardado - b;
    else if (conta == L'*') r = guardado * b;
    else if (conta == L'/') {
        if (b == 0) { limpar(); lstrcpyW(texto, L"Erro"); erro = TRUE; return; }
        r = guardado / b;
    }
    mostrar(r);
}

static void tecla(wchar_t c) {
    int n = lstrlenW(texto);
    if (erro) { limpar(); }
    if (c >= L'0' && c <= L'9') {
        if (novo) { texto[0] = c; texto[1] = 0; novo = FALSE; }
        else if (texto[0] == L'0' && !texto[1]) texto[0] = c;
        else if (n < 16) { texto[n] = c; texto[n + 1] = 0; }
    } else if (c == L',' || c == L'.') {
        if (novo) { lstrcpyW(texto, L"0,"); novo = FALSE; }
        else if (!wcschr(texto, L',') && n < 16) lstrcatW(texto, L",");
    } else if (c == L'+' || c == L'-' || c == L'*' || c == L'/') {
        if (conta && !novo) fechar();
        if (!erro) { guardado = valor(); conta = c; }
        novo = TRUE;
    } else if (c == L'=' || c == L'\r') {
        if (conta) fechar();
        conta = 0; novo = TRUE;
    } else if (c == L'%') {
        mostrar(conta == L'+' || conta == L'-' ? guardado * valor() / 100 : valor() / 100);
        novo = FALSE;
    } else if (c == L'~') {
        if (valor() != 0) mostrar(-valor());
    } else if (c == L'\b') {
        if (!novo && n > 1 && !(n == 2 && texto[0] == L'-')) texto[n - 1] = 0;
        else { lstrcpyW(texto, L"0"); novo = TRUE; }
    } else if (c == L'C' || c == L'c' || c == 27) limpar();
    SetWindowTextW(visor, texto);
}

static LRESULT CALLBACK janela(HWND h, UINT m, WPARAM w, LPARAM l) {
    switch (m) {
    case WM_CREATE: {
        HFONT grande = CreateFontW(34, 0, 0, 0, FW_NORMAL, 0, 0, 0, DEFAULT_CHARSET, 0, 0, 0, 0, L"Arial");
        HFONT media = CreateFontW(24, 0, 0, 0, FW_NORMAL, 0, 0, 0, DEFAULT_CHARSET, 0, 0, 0, 0, L"Arial");
        HINSTANCE i = ((CREATESTRUCTW *)l)->hInstance;
        visor = CreateWindowW(L"STATIC", texto, WS_CHILD | WS_VISIBLE | SS_RIGHT | SS_CENTERIMAGE, 10, 14, 4 * LARG - 20, 58, h, (HMENU)VISOR, i, NULL);
        SendMessageW(visor, WM_SETFONT, (WPARAM)grande, 0);
        for (int y = 0; y < 5; y++) for (int x = 0; x < 4; x++) {
            HWND b = CreateWindowW(L"BUTTON", TECLAS[y][x], WS_CHILD | WS_VISIBLE, x * LARG + 2, TOPO + y * ALT + 2, LARG - 4, ALT - 4, h, (HMENU)(INT_PTR)(100 + y * 4 + x), i, NULL);
            SendMessageW(b, WM_SETFONT, (WPARAM)media, 0);
        }
        return 0;
    }
    case WM_COMMAND:
        if (LOWORD(w) >= 100 && LOWORD(w) < 120) { tecla(CODIGOS[LOWORD(w) - 100]); SetFocus(h); }
        return 0;
    case WM_CHAR: tecla((wchar_t)w); return 0;
    case WM_DESTROY: PostQuitMessage(0); return 0;
    }
    return DefWindowProcW(h, m, w, l);
}

int WINAPI WinMain(HINSTANCE i, HINSTANCE a, LPSTR c, int como) {
    WNDCLASSW k = {0};
    RECT r = {0, 0, 4 * LARG, TOPO + 5 * ALT + 4};
    DWORD estilo = WS_OVERLAPPED | WS_CAPTION | WS_SYSMENU | WS_MINIMIZEBOX;
    MSG m;
    (void)a; (void)c;
    k.lpfnWndProc = janela; k.hInstance = i; k.lpszClassName = L"CalculadoraXos";
    k.hCursor = LoadCursor(NULL, IDC_ARROW); k.hIcon = LoadIcon(i, MAKEINTRESOURCE(1)); k.hbrBackground = (HBRUSH)(COLOR_BTNFACE + 1);
    RegisterClassW(&k);
    AdjustWindowRect(&r, estilo, FALSE);
    if (!CreateWindowW(k.lpszClassName, L"Calculadora", estilo | WS_VISIBLE, CW_USEDEFAULT, CW_USEDEFAULT, r.right - r.left, r.bottom - r.top, NULL, NULL, i, NULL)) return 1;
    (void)como;
    while (GetMessageW(&m, NULL, 0, 0) > 0) { TranslateMessage(&m); DispatchMessageW(&m); }
    return 0;
}
