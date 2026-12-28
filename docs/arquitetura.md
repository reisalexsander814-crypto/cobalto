# Arquitetura e plano

## Módulos

| Módulo | Papel | Depende de Android |
| --- | --- | --- |
| `nucleo` | Leituras com origem, histórico, formatos, leitura de `/proc` | Não |
| `janelas` | Regras de janelas: foco, empilhamento, mover, redimensionar | Não |
| `arquivos` | Arquivos em raízes autorizadas, pesquisa e lixeira | Não |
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

## Fases

Uma fase só termina com todos os testes aprovados no emulador. O teste no aparelho real fica em [testes.md](testes.md).

| Fase | Entrega | Situação |
| --- | --- | --- |
| 1 | Estrutura do desktop: ícones, barra, menu Iniciar, janelas | Feita, aguarda aprovação visual |
| 2 | Explorador, Navegador, Terminal e Editor | Os três primeiros feitos. Falta o Editor completo |
| 3 | Configurações, gerenciador de tarefas, monitor, notificações | Feitos em versão básica. Falta juntar processos e desempenho em um programa com abas |
| 4 | Multitarefa, atalhos, mouse e teclado | Atalhos e encaixe feitos. Falta teste com mouse real |
| 5 | Testes | Emulador feito. Falta celular real |
| Depois | Performance Engine | Só a [auditoria](auditoria-performance-engine.md) |
| Depois | Linux com Termux, Python, Git, Node.js, servidores e automações | Só o [estudo](linux-sem-root.md) |
