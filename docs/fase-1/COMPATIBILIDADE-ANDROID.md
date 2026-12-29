# Compatibilidade com o Android

Android 11 ou superior. Testado só no emulador com Android 14. O Infinix Hot 60 Pro foi lançado com Android 15.

## Consumo

| Situação | Memória (PSS) no emulador de 3 GB |
| --- | --- |
| Só a área de trabalho | 39 MB |
| Com o Navegador | 93 MB |
| Quatro janelas | 102 MB |
| Depois de 35 rodadas abrindo e fechando cinco programas | 161 MB, contra 159 MB no início (versão de testes) |

Não inclui o processo que o Android usa para as páginas. A abertura a frio levou de 0,9 a 1,1 s em cinco medidas. O APK tem 3,2 MB.

## Modos de uso

| Efeito | Econômico | Equilibrado | Desempenho |
| --- | --- | --- | --- |
| Animações e sombras | Não | Sim | Sim |
| Tela | Pede 60 Hz | Padrão do Android | Padrão do Android |
| Intervalo das leituras | 5 s | 2 s | 1 s |
| Páginas em espera no navegador | 1 | 6 | Todas, até faltar memória |
| Ritmo constante | Não | Não | Pedido ao Android, se o aparelho aceitar |

Nenhum modo muda CPU, GPU ou RAM. Se a tela aceita os 60 Hz e se o Infinix aceita o ritmo constante só dá para saber nele.

## Limites sem root

- Outros aplicativos abrem fora das janelas do X-OS e não podem ser fechados por ele.
- Wi-Fi e Bluetooth são ligados na tela do Android.
- Uso total da CPU, GPU e FPS de jogos não são informados a aplicativos comuns.
- A memória virtual aparece separada e nunca é somada à RAM.
