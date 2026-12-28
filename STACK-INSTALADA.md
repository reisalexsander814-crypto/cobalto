# Stack de desenvolvimento

Conferida em 28/12/2026. O ambiente de trabalho é um computador na nuvem com instalação de pacotes bloqueada. O que está como "não instalado" precisa ser instalado no seu notebook ou com a rede liberada.

## Em uso

| Item | Versão | Licença | Teste feito | Como remover |
| --- | --- | --- | --- | --- |
| Git | 2.43.0 | GPL-2.0 | Clonar e enviar este repositório | Já vinha no ambiente |
| GitHub CLI | 2.89.0 | MIT | Consultar as compilações | Já vinha no ambiente |
| Java | 21 aqui, 17 no GitHub | GPL-2.0 com exceção | Compilar e rodar testes | Já vinha no ambiente |
| Gradle | 8.13 (do projeto) | Apache-2.0 | Compilar no GitHub Actions | Remover `gradle/wrapper` |
| Android SDK e emulador | API 36 e API 35 | Termos do Google | Compilar o APK e testar no GitHub Actions | Remover o fluxo em `.github` |
| FFmpeg | 6.1.1 | GPL | Gerar e conferir um vídeo de 1 s | Já vinha no ambiente |
| ripgrep, jq | 14.1.0, 1.7 | MIT | Buscar texto e ler JSON | Já vinham no ambiente |
| Playwright MCP | 0.0.68 | Apache-2.0 | Abrir página local, clicar e capturar a tela | `npm uninstall -g @playwright/mcp` |

## Skills instaladas neste repositório

Ficam em `.claude/skills` e são carregadas quando o Claude abre este projeto. Para remover, apague a pasta da skill.

| Origem | Último commit | Licença | Skills |
| --- | --- | --- | --- |
| [android/skills](https://github.com/android/skills) (Google) | `c3391a1`, 24/12/2026 | Apache-2.0 | edge-to-edge, adaptive, jetpack-compose-performance, android-jni-security, android-permissions-security, android-intent-security, testing-setup |
| [chrisbanes/skills](https://github.com/chrisbanes/skills) | `a3114e5`, 28/12/2026 | Apache-2.0 | compose-state-and-effects, compose-component-design, compose-ui-testing-patterns, kotlin-concurrency-and-flow |

## Aprovados, ainda não instalados

Repositório mantido e licença clara. Nenhum foi testado ainda.

| Item | Último commit | Licença | Comando |
| --- | --- | --- | --- |
| [Context7](https://github.com/upstash/context7) | 28/12/2026 | MIT | Conector no aplicativo Claude, ou `npx ctx7 setup --claude`. Chave opcional |
| [Mobile MCP](https://github.com/mobile-next/mobile-mcp) | 25/12/2026 | Apache-2.0 | `claude mcp add mobile-mcp -- npx -y @mobilenext/mobile-mcp@latest`. Precisa de `adb`. Desligue a telemetria com `MOBILEMCP_DISABLE_TELEMETRY=1` |
| [Chrome DevTools MCP](https://github.com/ChromeDevTools/chrome-devtools-mcp) | 28/12/2026 | BSD-3-Clause | Pelo marketplace de plugins do Claude Code. Use `--no-usage-statistics` |
| [GitHub MCP](https://github.com/github/github-mcp-server) | 24/12/2026 | MIT | Só no notebook. Pede login; aqui o `gh` já resolve |
| [faster-whisper](https://github.com/SYSTRAN/faster-whisper) | 21/12/2026 | MIT | `pip install faster-whisper`. Tem legenda palavra a palavra |
| [Remotion](https://github.com/remotion-dev/remotion) | 28/12/2026 | Própria | `npx create-video@latest`. Grátis para pessoa física e empresa de até 3 pessoas |
| Android Studio | | Termos do Google | Instalar no notebook, pelo site oficial |

## Pulados

| Item | Motivo |
| --- | --- |
| android-skills-mcp | Reempacota as skills do Google, que já estão instaladas direto da fonte. Último commit em 08/09/2026 |
| Filesystem, Git, Fetch | Repetem o que o Claude já faz |
| Sequential Thinking | Ocupa contexto sem ganho claro |
| dpconde/claude-android-skill | Dois commits, parado desde 07/12/2025, e repete as outras |
| Lightrion | Depende de um servidor externo com token, que você não autorizou |
| HyperFrames | Apache-2.0 e ativo, mas faz o mesmo que o Remotion. Escolha um dos dois |
| Supabase, Toolbox, Sentry, Figma | Sob demanda. O X-OS não usa nenhum deles |
| Ferramentas de jogos 3D | O X-OS não tem 3D. Escolher o motor quando existir um projeto de jogo |
| Docker | Instalado, mas o serviço não roda neste ambiente |

## Pendências do teste final

- Context7: conectado no aplicativo Claude em 28/12/2026.
- Projeto Android descartável: não criado. O APK do próprio X-OS já prova a compilação.
