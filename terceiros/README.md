# Código de terceiros

`terminal-emulator` e `terminal-view` vêm do [Termux](https://github.com/termux/termux-app), commit `e61a5be` (20/12/2026).

**Licença.** O Termux é GPLv3, e o arquivo `LICENSE-termux.md` cita estas duas bibliotecas como exceção, sob Apache 2.0. O texto da exceção é curto e parte do código é mais nova que o projeto original. Antes de publicar ou vender o aplicativo, confirme esse ponto com os autores ou com um advogado.

**Alterações feitas aqui**

- Arquivos de compilação reescritos para o Gradle deste projeto.
- `Android.mk`: páginas de memória de 16 KB.
- `TerminalSession.java`: uma falha ao abrir a sessão lança exceção em vez de encerrar o aplicativo.
