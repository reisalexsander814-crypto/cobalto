# Relatório da versão 0.4

Compilação `56a0ffe`, 28/12/2026. Testada só no emulador. Nenhum celular real foi usado.

## O que foi corrigido

- O Terminal perdia o texto digitado com o celular deitado e o teclado aberto.
- O teclado virtual abria sozinho ou continuava aberto ao trocar de janela.
- Copiar e colar pelo teclado físico não era garantido no Explorador.
- As frequências da CPU apareciam como 0 MHz.
- A calculadora não cabia em janelas pequenas.
- As janelas se perdiam depois de um encerramento inesperado.

## O que foi desenvolvido

- Área de trabalho com ícones móveis e menus de contexto, barra de tarefas, menu Iniciar com pesquisa e visão geral das janelas.
- Encaixe nas bordas, atalhos de teclado, modo deitado e escala da interface.
- Explorador com memória do celular, pesquisa e lixeira.
- Navegador com abas, favoritos e downloads.
- Reprodutor, visualizador de imagem e PDF, calculadora e lista de aplicativos.
- Tema claro e escuro, papéis de parede, notificações do X-OS e calendário.

## O que está pendente

- Aprovação visual.
- Editor completo e gerenciador de tarefas com abas.
- Performance Engine: só a auditoria está pronta.
- Linux, Python, Git, Node.js, servidores e automações.
- Teste no Infinix Hot 60 Pro e no Realme Note 60.

## O que depende de permissão

| Recurso | Permissão |
| --- | --- |
| Ver a memória do celular | Todos os arquivos |
| Mostrar notificações | Notificações |
| Mudar o brilho do Android | Não usada: o X-OS muda só o brilho da própria tela |

## O que é impossível sem root

- Abrir aplicativos do Android dentro das janelas do X-OS.
- Ligar ou desligar Wi-Fi e Bluetooth direto: o Android exige o painel dele.
- Encerrar outros aplicativos, mudar CPU ou GPU e aumentar a RAM.
- Ler o uso da GPU ou o FPS de outros jogos.

## Consumo no emulador (3 GB de RAM)

| Situação | Memória (PSS) |
| --- | --- |
| Só a área de trabalho | 38 MB |
| Com o Navegador | 91 MB |
| Quatro janelas | 101 MB |

Não inclui o processo separado que o Android usa para desenhar páginas. A abertura a frio levou de 0,8 a 2,8 segundos em cinco medidas. O APK tem 3,2 MB.

## Resultado dos testes

- Emulador Android 14: 39 de 39 aprovados.
- Testes de unidade e análise do código (lint): aprovados.
- Versão entregue: nenhuma falha registrada durante a demonstração.

## Local do APK

`cobalto.apk`, na ramificação `resultados`.
