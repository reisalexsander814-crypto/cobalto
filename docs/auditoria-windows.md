# X-OS: auditoria antes do motor de Windows

28/12/2026, versão 0.4 (compilação `56a0ffe`). Aparelho de referência: Infinix Hot 60 Pro X6885, Helio G200, Mali-G57 MC2. **Nada foi testado nesse aparelho ainda.** Os testes citados são do emulador com Android 14.

## Situação das funcionalidades

| Situação | Itens |
| --- | --- |
| Completas no emulador | Área de trabalho, barra de tarefas, menu Iniciar, janelas (mover, redimensionar, minimizar, maximizar, encaixar), Explorador com lixeira, Navegador com abas, downloads, Terminal com comandos do Android, tela em pé e deitada, atalhos de teclado, recuperação após encerramento |
| Incompletas | Editor sem abas nem cores; processos e desempenho separados; mouse e teclado Bluetooth sem teste com aparelho real |
| Simuladas | Nenhuma encontrada. Dados que o Android não libera aparecem como indisponíveis |
| Inexistentes | Programas do Windows, Vulkan, controles de jogo, perfis por jogo, PC remoto, Linux |

## Parte técnica

| Item | Resultado |
| --- | --- |
| ARM64 | O APK traz bibliotecas arm64-v8a |
| GPU e Vulkan | O X-OS não usa nem detecta Vulkan |
| Bibliotecas | Compose, Material 3, AndroidX e terminal do Termux |
| Memória | 38 MB na área de trabalho, 101 MB com quatro janelas, sem contar o processo das páginas da internet |
| Permissões | Internet, estado da rede, Bluetooth, notificações, serviço em primeiro plano, todos os arquivos e pedido de desinstalação |
| Risco para versão pública | A chave de assinatura atual é só de testes |

## Motor escolhido

Base: Winlator Mali 1.2.1, de código aberto e feito para chips Mali. O autor encerrou essa versão e segue em outro projeto, o Orion.

| Componente | Situação na base |
| --- | --- |
| Wine/Proton | Baixado pelo usuário na primeira abertura |
| Box64 e FEXCore | Incluídos |
| DXVK, vkd3d e tradução de texturas para Mali | Incluídos |
| Driver Turnip | Existe no pacote, mas é só para Adreno. Não deve ser usado no Mali |
| PRoot | Não é necessário nessa base |

O motor precisa mirar uma versão antiga do Android. Por isso ficaria em um segundo aplicativo, aberto pelo X-OS.

**Situação:** compilado como X_os.1. Instala e abre no emulador. Nenhum programa do Windows foi executado ainda.

## GTA V e FiveM

| Etapa | Estado | Observação |
| --- | --- | --- |
| Rockstar Games Launcher | Não testado | |
| GTA V Legacy | Não testado | Jogo pesado para este chip |
| FiveM: abrir | Não testado | Usuários relatam que abre em modo limitado no Wine |
| FiveM: entrar em servidor público | Barreira conhecida | Ver abaixo |

**Barreira exata:** a proteção contra trapaça do FiveM se chama Adhesive e não aceita o Wine. O FiveM então abre em modo inseguro, e a maioria dos servidores fica indisponível. Como todo emulador desse tipo usa o Wine, isso vale para Winlator, GameHub e X-OS. Só a equipe do FiveM pode mudar isso. O X-OS não vai burlar essa proteção.

Fontes: [modo inseguro no Wine](https://forum.cfx.re/t/linux-game-client/67676?page=2) e [pedido de suporte](https://forum.cfx.re/t/opt-in-wine-proton-build-to-help-the-community-identify-what-adhesive-needs/5434705). São mensagens do fórum oficial, a maioria de usuários.

## PC remoto

É o caminho viável para FiveM: o jogo roda em um PC com Windows e a imagem chega ao celular. O Moonlight (celular) e o Sunshine (PC) são abertos, com licença GPL 3. Usar esse código dentro do X-OS obriga a publicar o código do aplicativo resultante. Abrir o Moonlight instalado, a partir do X-OS, não exige isso.

## Comparação com o Winlator

Ainda não há medidas. A tabela só será preenchida com os dois aplicativos testados no mesmo celular, com o mesmo programa.

## Etapas propostas

1. Compilar o motor e abrir um programa simples no Infinix.
2. Jogo leve, com medida de FPS e temperatura.
3. GTA V Legacy offline.
4. Perfis por jogo, controles e integração com o menu Iniciar.
5. PC remoto.
6. Linux.
