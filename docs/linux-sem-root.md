# Linux sem root: o que dá para fazer

Investigação para a etapa 4. A decisão ainda precisa ser provada em um aparelho com Termux.

## A regra que decide tudo

Um aplicativo que mira o Android 10 ou superior [não pode executar programas gravados na própria pasta](https://developer.android.com/about/versions/10/behavior-changes-10#execute-permission). Só executa o que veio dentro do APK. Baixar um Debian e rodá-lo diretamente dentro do X-OS está fora.

## Opções

| Opção | Serve? | Por quê |
| --- | --- | --- |
| Toybox | Já em uso | Vem no Android. É o que dá `ls`, `grep`, `tar` e outros no Terminal |
| BusyBox | Possível, pouco ganho | Precisaria ir dentro do APK. Repete quase tudo do Toybox. Licença GPLv2 |
| Termux | **Recomendado** | Traz Python, Node.js, Git e compiladores prontos, com atualizações. É outro aplicativo, comandado pelo X-OS |
| PRoot | Sim, dentro do Termux | Permite o Debian ARM64 sem root. Mais lento que o Termux puro |
| Python dentro do APK | Possível | Aumenta bastante o APK, e pacotes com código nativo teriam de ir junto |
| Node.js dentro do APK | Possível | Mesmo problema, e depende de versões adaptadas para Android |
| Baixar a mira para Android 9 | Descartado | Liberaria a execução, mas perde proteções e o Android passa a alertar na instalação |

## Caminho proposto

1. A pessoa instala o Termux pela F-Droid ou pelo GitHub oficial. A versão da Play Store é diferente.
2. No Termux, ativa `allow-external-apps=true`. No Android, concede ao X-OS a permissão de executar comandos no Termux.
3. O X-OS envia comandos pelo [mecanismo oficial do Termux](https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent) e mostra a saída.
4. O Debian é instalado com `proot-distro`, dentro do Termux.

## Limites que continuam

- A saída devolvida pelo Termux é cortada em cerca de 100 KB. Para uso interativo será preciso uma ponte local, a ser projetada.
- No Realme Note 60 com 3 GB de RAM, Debian com XFCE deve ser pesado. Primeiro o terminal, depois a interface gráfica.
- O Android pode encerrar processos demais em segundo plano.
