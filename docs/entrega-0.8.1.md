# Entrega 0.8.1: atualização de verdade

31/12/2026, ramificação `versao-0.8.1`, feita sobre a 0.8.0.

| Mudança | Arquivos principais |
| --- | --- |
| O X-OS procura versão nova toda vez que é aberto, e não mais a cada 12 horas | `Atualizador`, `Sistema` |
| Um toque em Atualizar baixa, confere e instala pelo instalador de pacotes do Android | `Atualizador`, `RespostaDaInstalacao` |
| Do Android 12 em diante, troca a versão sem outra tela. Se o Android quiser confirmar, a tela dele aparece | idem |
| Na primeira vez, pede "Permitir desta fonte" e continua sozinho na volta | idem |
| Análise do aparelho e Testes do aparelho em um programa, com abas e um só relatório | `TelaDeDiagnostico`, `TelaDeTestes` |
| Toda ramificação `versao-*` que passa nos testes é publicada em `atualizacoes` | `.github/publicar.sh`, `android.yml` |

## Como publicar

Aumente `versionCode` e `versionName`, escreva `NOVIDADES` e envie para uma ramificação `versao-*`. Se algum teste falhar, nada é publicado. Uma assinatura diferente da publicada também impede.

## Limitações

- O Android fecha o X-OS para trocar a versão e não o deixa reabrir sozinho. Com as notificações permitidas, um aviso traz de volta.
- O servidor do GitHub pode levar alguns minutos para mostrar a versão nova.
- O APK continua com a chave de testes, que é pública. Quem tem acesso de escrita ao repositório controla o que os celulares recebem.
