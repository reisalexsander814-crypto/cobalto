# Plano multiplataforma

**A prova deu certo.** O módulo `janelas` virou Kotlin Multiplatform. Os mesmos 16 testes passam na versão usada pelo Android e em uma versão nativa para Linux, sem Java.

| Módulo | Pode ser compartilhado? | O que falta |
| --- | --- | --- |
| `janelas` | Já é | Nada |
| `nucleo` | Sim | Trocar arquivos, números e datas do Java |
| `arquivos` | Em Windows, Linux e macOS, como está | Outra versão para iPhone e web |
| Telas do `app` | Em boa parte, com Compose Multiplatform | Separar ícones, textos e janelas de permissão |
| `monitor`, `terminal`, navegador, mídia | Não | Um adaptador por sistema |

## Limites por sistema

| Sistema | Limite principal |
| --- | --- |
| Windows, Linux e macOS | Nenhum impeditivo. O macOS exige assinatura paga para distribuir |
| iPhone e iPad | Sem terminal local e sem programas do Windows |
| Web | Sem acesso ao sistema. A tecnologia ainda é beta |

## Ordem

1. Terminar a divisão de `Sistema`.
2. Compartilhar `nucleo`.
3. Mover Tema e Calculadora para um módulo de telas compartilhado.
4. Abrir a primeira janela em um computador.

Nenhum aplicativo para outra plataforma foi criado nesta fase.
