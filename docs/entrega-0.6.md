# Entrega 0.6

Commit `03d0374`, 29/12/2026, ramificação `entrega-0.6`. Sem inteligência artificial, a pedido.

**Objetivo:** tornar visível o que o X-OS faz e permitir testar e atualizar pelo próprio aplicativo.

| Mudança | Arquivos principais | Estado |
| --- | --- | --- |
| Três áreas de trabalho | `janelas`, `Desktop`, `BarraDeTarefas` | Implementada e testada no emulador |
| Central de jogos | `Jogos`, `TelaDeJogos`, `Medida` | Implementada. Falta medir uma partida real |
| Testes do aparelho e relatório | `Testes`, `TelaDeTestes` | Implementada. Falta o uso no Infinix |
| Atualização pelo X-OS | `Atualizador`, `TelaDeAtualizacao` | Conferência testada. A instalação completa só pode ser vista na próxima versão |
| Permissões dos aplicativos | `AplicativosDoAndroid`, `TelaDeAplicativos` | Implementada e testada no emulador |
| Ícones e novidades para quem atualiza | `Sistema`, `Configuracoes` | Implementada e testada no emulador |
| Tempo de saída registrado no Histórico | `MainActivity` | Implementada |

**Testes:** 50 de interface e 2 de integração aprovados no emulador com Android 14; 50 de unidade. A atualização da 0.4 para a 0.6 manteve os arquivos.

**Limitações**

- A Central de jogos não lê FPS e não muda nada dentro dos jogos.
- Nenhum programa do Windows foi executado ainda.
- O APK continua assinado com a chave de testes, que é pública.

**Riscos:** baixo para os dados. Sessões e configurações antigas continuam sendo lidas.

**Não feito:** inteligência artificial, automação, extensões, ULTRON, Windows, Linux, sincronização e melhorias do Editor.

**Próxima etapa:** corrigir o que o relatório do Infinix mostrar.

## Publicar uma versão

A ramificação `atualizacoes` tem só `cobalto.apk` e `versao.json`. O X-OS lê esse arquivo e oferece a versão quando o código for maior que o instalado.
