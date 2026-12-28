# Arquitetura e plano

## Módulos

| Módulo | Papel | Depende de Android |
| --- | --- | --- |
| `nucleo` | Leituras com origem, histórico, formatos, leitura de `/proc` | Não |
| `janelas` | Regras de janelas: foco, empilhamento, mover, redimensionar | Não |
| `arquivos` | Gerenciador de arquivos preso à pasta do X-OS | Não |
| `monitor` | Sensores, memória, bateria, rede e processos | Sim |
| `terminal` | Sessão de shell e a tela dela | Sim |
| `terceiros/*` | Emulador de terminal do Termux | Sim |
| `app` | Desktop, programas e ligação entre os módulos | Sim |

Um módulo não conhece o outro, exceto pelo `nucleo`. Quem os liga é a classe `Sistema`, no `app`.

## Regras

- **Dado real ou ausência explicada.** `Leitura` só tem duas formas: valor com origem, ou indisponível com motivo.
- **Nada falso no menu.** Um programa só entra no menu quando funciona.
- **Falha isolada.** Cada shell é outro processo do sistema. Erros de leitura e de arquivo viram mensagem na janela.
- **Limite do isolamento.** Os módulos em Kotlin dividem o processo do aplicativo. Um defeito grave em um deles ainda pode fechar o X-OS inteiro, mas não o Android. A falha fica no Histórico.

## Limites do Android sem root

- O uso total da CPU, os sensores térmicos e a GPU são bloqueados ou variam por aparelho. O Monitor mostra o que conseguir ler.
- Só os processos do próprio X-OS são visíveis.
- Um aplicativo que mira o Android 10 ou superior [não pode executar programas gravados na própria pasta](https://developer.android.com/about/versions/10/behavior-changes-10#execute-permission). Por isso Python, Git, Node.js e Debian precisam rodar dentro do Termux, comandado pelo X-OS.
- O [comando externo do Termux](https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent) exige uma permissão concedida por você e `allow-external-apps=true` na configuração dele.

## Etapas

Uma etapa só é concluída com todos os testes aprovados no emulador. O teste no aparelho real é registrado à parte, em [testes.md](testes.md).

| Etapa | Entrega | Critério de aceitação |
| --- | --- | --- |
| 1 | Tela cheia e saída | Sair 20 vezes seguidas |
| 2 | Desktop, terminal, arquivos, editor, monitor, processos, histórico, configurações | Comandos reais no shell, arquivos no disco, janelas e texto preservados, saída encerra os shells |
| 3 | Sessões que continuam em segundo plano, com notificação, e janelas restauradas ao reabrir | Um comando longo termina com o X-OS minimizado |
| 4 | Linux: conexão com Termux, Debian por PRoot, Python, Git e Node.js | `python3`, `git` e `node` respondem a versão no Debian |
| 5 | Servidores locais, automações e scripts agendados | Iniciar, consultar e parar um servidor; uma automação roda no horário |
| 6 | System Control e Gaming Control com as APIs permitidas | Cada controle altera o ajuste real e o relê |
| 7 | XFCE gráfico e telas maiores | Abrir um programa gráfico do Debian |

## Situação dos 15 módulos

| Módulo pedido | Situação |
| --- | --- |
| 1. Desktop com janelas | Etapa 2 |
| 2. Terminal | Etapa 2 |
| 3. Debian ARM64 | Pendente, etapa 4 |
| 4. XFCE | Pendente, etapa 7 |
| 5. Arquivos | Etapa 2, na pasta do X-OS; importa e exporta para o celular |
| 6. Python, Shell, Git, Node.js | Shell na etapa 2; o resto pendente, etapa 4 |
| 7. Editor | Etapa 2, sem cores de sintaxe |
| 8. Servidores locais | Pendente, etapa 5 |
| 9. Monitoramento | Etapa 2 |
| 10. Gaming Control | Pendente, etapa 6 |
| 11. System Control | Pendente, etapa 6 |
| 12. Processos | Etapa 2 |
| 13. Automações | Pendente, etapa 5. Já é possível criar e executar scripts `.sh` |
| 14. Segurança e permissões | Parcial: lista as permissões reais |
| 15. Histórico e recuperação | Parcial: eventos, falhas, encerramentos e rascunhos |
