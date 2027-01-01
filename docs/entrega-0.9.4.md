# Entrega 0.9.4: emulador instalado pelo próprio X-OS

Feita sobre a 0.9.3.

| Mudança | Arquivos principais |
| --- | --- |
| Emulação tem um botão só, Instalar emulador, que baixa, instala e configura pelo chip e pela memória | `TelaDoWindows`, `Emulacao` |
| A tela do Winlator deixou de ser a entrada principal e ficou em Ajustes avançados | `TelaDoWindows` |
| A Loja não oferece mais o GameNative, e quem procura um emulador é levado à Emulação | `Loja`, `TelaDaLoja` |
| O programa aberto fica em uma tarefa própria, como no Winlator original, e reabrir não recomeça | `emulador/adaptar.py` |
| Se fechar sozinho, o X-OS mostra o motivo registrado pelo Android | `PonteDoXos`, `Emulacao` |
| Barra de tarefas clássica do Wine (`WINE_TASKBAR_STYLE=classic`) | `emulador/adaptar.py` |
| Navegador (Pale Moon), loja de programas, calculadora e programas do Wine na área de trabalho do Windows virtual | `emulador/programas`, `ProgramasBasicos` |

Quem já tem o motor 3 baixa só a diferença.

## Limitações

- A Microsoft Store, o Edge e a Calculadora da Microsoft não rodam no Wine e não podem ser redistribuídos. No lugar: uma página com programas leves, o Pale Moon, que já vinha no Winlator Mali, e uma calculadora própria.
- O emulador continua sendo um pacote à parte, sem ícone. O Android pede a confirmação da instalação.
- Em 01/01/2027, a área de trabalho do Windows virtual abriu no celular do dono do projeto. Ainda falta ver um programa ou jogo.
- O emulador de testes não roda o Wine: a correção do fechamento só pode ser confirmada no celular.
