# Performance Engine: auditoria antes de implementar

Alvo: Infinix Hot 60 Pro (X6885), Android 15, XOS 15.1, Helio G200, 8 GB de RAM. Baseada na documentação pública do Android em 28/12/2026. **Nada foi verificado no aparelho ainda.** Os itens marcados com (testar) dependem do que a fabricante liberou.

## Funciona sem root e sem ADB

| Recurso | Como | Observação |
| --- | --- | --- |
| RAM total, livre e pressão | `ActivityManager.MemoryInfo` | Já existe no X-OS |
| Armazenamento | `StatFs`, `StorageStatsManager` | Tamanho por aplicativo exige a permissão "Acesso ao uso" |
| Bateria: carga, tensão, temperatura | `BatteryManager` | Já existe. Ciclos de carga (testar) |
| Limitação por calor | `PowerManager.getCurrentThermalStatus` | Já existe |
| Margem térmica prevista | `PowerManager.getThermalHeadroom` | Estimativa. Pode não ter valor (testar) |
| Frequência por núcleo | `/sys/devices/system/cpu` | (testar) |
| Tempo de uso por aplicativo | `UsageStatsManager` | Exige "Acesso ao uso", concedido por você em uma tela do Android |
| Consumo do próprio X-OS | `/proc`, `Debug.getPss`, `HealthStats` | Dados completos |
| Limpar o cache do X-OS | Apagar a própria pasta de cache | Livre |
| Limpar o cache dos aplicativos | `ACTION_CLEAR_APP_CACHE` | O Android mostra uma confirmação e faz a limpeza. Exige "todos os arquivos" |
| Achar arquivos grandes, repetidos e antigos | Explorador do X-OS | Exige "todos os arquivos". Vai para a Lixeira, nunca apaga direto |
| Abrir jogos e as telas de ajuste deles | Atalhos oficiais | Economia de bateria, não perturbe e tela |

## Só com ADB, pelo computador ou pela depuração sem fio

Perde o efeito ou precisa ser refeito depois de reiniciar, conforme o item. Fica como módulo opcional e desligado.

| Recurso | Observação |
| --- | --- |
| Modo de jogo por aplicativo (`cmd game`) | A troca do modo é reservada a aplicativos do sistema. O jogo precisa aceitar (testar) |
| Uso total da CPU e de cada processo (`dumpsys cpuinfo`, `top`) | O shell do ADB enxerga; um aplicativo, não |
| Sensores térmicos (`dumpsys thermalservice`) | (testar) |
| Restringir aplicativos em segundo plano (`cmd appops`) | Pode atrasar notificações do aplicativo restringido |
| Escala das animações do Android | Muda a sensação de rapidez, não a velocidade |

## Impossível sem root ou sem ser aplicativo do sistema

| Recurso | Motivo |
| --- | --- |
| Encerrar processos de outros aplicativos | Desde o Android 14, a função só alcança os do próprio aplicativo |
| Mudar frequência de CPU ou GPU | Reservado ao kernel e ao sistema |
| Aumentar a RAM | Não existe. A "RAM estendida" do XOS usa armazenamento e é controlada pelo XOS |
| Uso, frequência e temperatura da GPU | Sem API no Android 15 |
| Margem de CPU e GPU (`getCpuHeadroom`, `getGpuHeadroom`) | Só a partir do Android 16, se o aparelho oferecer |
| FPS de outros jogos | Sem API para aplicativos comuns |
| Controlar o modo de jogo do XOS | Não encontrei API pública. O X-OS pode, no máximo, abrir a tela |

## Proposta para cada item pedido

1. **Monitoramento:** ampliar o Desempenho com histórico em gráfico e margem térmica.
2. **Diagnóstico:** regras claras sobre medidas reais, como pouca RAM livre, armazenamento acima de 90 % e calor. Cada aviso mostra a medida que o causou.
3. **Limpeza:** só com sua confirmação, item por item, usando a Lixeira.
4. **Perfis:** mudam o que o X-OS controla: animações, brilho, tela ligada, intervalo das leituras e quantas páginas ficam na memória. Não prometem acelerar o Android.
5. **Game Center:** lista de jogos instalados, atalhos para as telas oficiais e medidas de bateria e calor antes e depois da partida. Sem FPS falso.
6. **Recursos do X-OS:** memória por janela e botão para descartar páginas.
7. **Linux:** o mesmo plano de [linux-sem-root.md](linux-sem-root.md).
8. **Inteligência artificial:** o modelo local do Google (Gemini Nano) só roda em aparelhos de uma lista oficial, na qual não encontrei o Hot 60 Pro. Alternativa: as regras do item 2 funcionam sem internet, e uma análise por IA na nuvem seria opcional, com a sua chave e mostrando antes o que será enviado.

## Regras

- Nenhum "acelerador", limpeza de RAM ou contador decorativo.
- Nenhum serviço permanente. Leituras só com a janela aberta.
- Tudo o que é estimativa aparece como estimativa.
