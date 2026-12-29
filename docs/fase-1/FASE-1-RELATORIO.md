# Fase 1: relatório

Versão 0.5.0, commit `4cb0707`, 29/12/2026, ramificação `fase-1-fundacao`. Partiu do commit `77e28c8` (versão 0.4), que continua intacto em `xos-reconstrucao`.

**A Fase 1 ainda não está concluída.** O código está pronto e aprovado no emulador. Faltam o teste no Infinix e a chave de lançamento.

## Critérios

| Critério | Situação |
| --- | --- |
| Código protegido e organizado | Feito |
| Assinatura de lançamento segura | **Pendente.** O mecanismo está pronto; falta criar a chave ([como fazer](SEGURANCA-XOS.md)) |
| Backup implementado e recuperação testada | Feito no emulador. Falta usar o seletor de arquivos no celular |
| Classe `Sistema` organizada | Feito em parte: de 694 para 507 linhas. O restante está em [ARQUITETURA-XOS.md](ARQUITETURA-XOS.md) |
| Módulos existentes funcionando | Feito: os 39 testes da 0.4 continuam aprovados |
| Testes e compilação de lançamento | Feito |
| APK instalável | Feito, inclusive por cima da 0.4 |
| Funcionamento no Infinix | **Pendente** ([lista de testes](TESTES-RESULTADOS.md)) |
| Consumo medido | Feito no emulador. Falta bateria e temperatura no celular |
| X_os.1 avaliado e comparado com o Winlator | Avaliado pelo código. **Comparação no celular pendente** |
| Termux documentado e validado | Feito no emulador, com o Termux oficial |
| Arquitetura pronta para IA e outras plataformas | Contratos e primeiro módulo compartilhado feitos |

## O que foi implementado

- **Backup e restauração** em Configurações, com conferência de cada arquivo.
- **Modos Econômico, Equilibrado e Desempenho**, com efeitos reais e descritos na tela.
- **Memória virtual** separada da RAM e **tempo de abertura** no Desempenho.
- **Programas do Windows** (experimental): lê os atalhos exportados e pede ao X_os.1 para abrir o escolhido.
- **Linux pelo Termux** (experimental): conexão, permissão e instalação seletiva de Python, Git, Node.js e Nano.
- **Compartilhar** arquivos e **encerrar as sessões dos sites**.
- **Módulo `janelas` compartilhado**, testado também sem Java e sem Android.

## O que foi corrigido

- Um envio em qualquer ramificação substituía o APK estável. Agora cada ramificação guarda os próprios resultados.
- As páginas escondidas do navegador ficavam todas na memória. Agora há um limite por modo.

## O que falhou no caminho

- Duas vezes, na primeira execução completa, o emulador levou mais de 10 s para fechar a tela depois de tocar em Sair. Nas duas execuções seguintes, as 42 saídas levaram menos de 2 s. **A causa não foi encontrada.** Os testes agora registram o tempo de cada saída, e o item está na lista do Infinix.

## O que ficou incompleto

- O Editor continua simples: sem abas, número de linha nem cores.
- Não há backup automático nem integração direta com o Google Drive. O seletor do Android permite salvar nele, se o aplicativo estiver instalado.
- Os avisos do X-OS não incluem os de outros aplicativos.

Documentos: [arquitetura](ARQUITETURA-XOS.md), [segurança](SEGURANCA-XOS.md), [backup](BACKUP-RECUPERACAO.md), [compatibilidade](COMPATIBILIDADE-ANDROID.md), [Winlator](WINLATOR-AVALIACAO.md), [multiplataforma](MULTIPLATAFORMA-PLANO.md), [testes](TESTES-RESULTADOS.md), [instalação](INSTALACAO-XOS.md) e [próxima fase](PROXIMA-FASE.md).
