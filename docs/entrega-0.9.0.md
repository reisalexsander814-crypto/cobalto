# Entrega 0.9.0: emulador dentro do X-OS e Loja

31/12/2026, ramificação `versao-0.9.0`, feita sobre a 0.8.1.

| Mudança | Arquivos principais |
| --- | --- |
| O motor perdeu o ícone próprio. Os programas abrem por cima do X-OS, na mesma tarefa, e voltam para ele | `emulador/adaptar.py`, `Emulacao` |
| Preparar emulação: um toque lê o aparelho, baixa, instala, traz o Proton e cria o Windows virtual ajustado | `Emulacao`, `TelaDoWindows`, `emulador/java` |
| Quem tem o motor antigo baixa só a diferença, perto de 5 MB em vez de 410 | `emulador/remendo.py`, `InstaladorDoMotor` |
| Remover emulador, sem afetar o resto | `Emulacao` |
| Arquivos `.exe` abrem pelo Explorador, e os programas instalados no Windows virtual aparecem na lista | `Sistema`, `ProgramasDoWindows` |
| Loja com Início, Jogos, Aplicativos e Do PC | `Loja`, `TelaDaLoja` |
| Barra de tarefas no centro em telas largas; menu com Fixado, Todos os aplicativos e Recomendações | `BarraDeTarefas`, `MenuIniciar` |

## Por que o motor ainda é um pacote separado

O Android só deixa executar programas baixados em aplicativos com o alvo antigo 28. O X-OS usa o 36. Juntar os dois tiraria do X-OS a atualização sem outra tela. Por isso o motor continua sendo um pacote, mas escondido: não tem ícone, só o X-OS consegue abri-lo (permissão `io.xos.permission.MOTOR`, por assinatura) e só aparece na lista de aplicativos das configurações do Android.

## Limitações

- **Nenhum programa do Windows foi visto rodando até agora.** No emulador de testes, o preparo termina e o motor tenta iniciar o Wine, mas o processador é x86 e o motor é ARM. Só o celular pode mostrar.
- A Steam pelo motor é experimental. O motor passa `-cef-disable-gpu -no-cef-sandbox`, usados para evitar a tela preta, sem garantia.
- Jogos com antitrapaça forte não abrem.
- O preparo usa cerca de 2 GB depois de pronto, e mais durante a instalação.
- A Loja só leva à loja do Android ou ao endereço oficial. Os instaladores do Windows não têm resumo fixo, porque mudam a cada versão: a conferência é a conexão segura com o site oficial.
- O APK continua com a chave de testes, que é pública. A permissão por assinatura tem a mesma fraqueza.
