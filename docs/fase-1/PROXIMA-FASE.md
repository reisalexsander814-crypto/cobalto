# Fase 2: X-OS controlável por IA

Começa quando os testes do Infinix estiverem feitos. Este documento é a especificação; **nada de IA foi implementado**.

## Peças

| Peça | Responsabilidade |
| --- | --- |
| Provider Adapter | Traduz um provedor para o formato do X-OS. Dois no início: OpenAI (Responses API) e APIs compatíveis |
| Model Registry | Modelos disponíveis, preço e limites |
| Authentication Manager | Guarda as chaves no cofre do Android. Fora do backup, do histórico e do código |
| Tool Registry | Lista fechada de ferramentas, cada uma com nível e formato de entrada |
| Permission Manager | Decide: permitir, perguntar ou recusar |
| Task Manager | Executa uma tarefa por vez, com limite de passos, tempo e gasto |
| Execution History | O que foi pedido, decidido, feito e o resultado |

## Fluxo

1. O modelo pede uma ferramenta pelo nome, com dados estruturados.
2. O X-OS confere se ela existe, se os dados são válidos e se o nível permite.
3. Se for uma ação crítica, a pessoa vê exatamente o que vai acontecer e confirma.
4. O X-OS executa, registra e devolve o resultado.

O texto do modelo nunca é executado como código. Texto de páginas e arquivos entra como dado, nunca como ordem.

## Níveis e primeiras ferramentas

| Nível | Ferramentas | Já existe no X-OS como |
| --- | --- | --- |
| 1. Observador (padrão) | Ler desempenho, listar pastas autorizadas | `MonitorDeHardware`, `Explorador` |
| 2. Assistente | Abrir programas e páginas, organizar janelas, criar pastas | `Sistema`, `Explorador` |
| 3. Operador | Criar e editar arquivos na pasta da tarefa, comandos permitidos | `Explorador`, `Termux` |
| 4. Administrador | Instalar, mudar configurações. Sempre com confirmação | Tela do Android |

## Interromper e recuperar

- O botão de parar fica sempre visível e cancela a tarefa e os comandos dela.
- Antes de mudar um arquivo, o X-OS guarda a versão anterior.
- Apagar significa mover para a Lixeira.

## Pronto quando

O ChatGPT, pela API e com a sua chave, criar uma pasta e abrir um programa no Infinix; um pedido acima do nível for recusado; e o botão de parar interromper uma tarefa em andamento.

## Antes de começar

- Chave da API da OpenAI, com limite de gasto. A assinatura do ChatGPT não inclui a API.
- Chave de lançamento criada.
