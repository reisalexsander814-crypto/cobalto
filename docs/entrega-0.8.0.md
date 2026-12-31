# Entrega 0.8.0: visual CORELINE e motor do Windows

31/12/2026, ramificação `versao-0.8.0`, feita sobre a 0.7.1.

| Mudança | Arquivos principais |
| --- | --- |
| Cores, letra, símbolo, 33 ícones, papel de parede e ícone do aplicativo | `Tema`, `res/drawable`, `res/font`, [identidade](identidade-coreline.md) |
| Janela em uso com linha de luz, barra de tarefas maior | `Desktop`, `BarraDeTarefas` |
| Programas do Windows virou Emulação, com quatro passos e o estado de cada um | `TelaDoWindows` |
| Baixar e instalar o X_os.1 pelo X-OS, com conferência SHA-256 e continuação do último pedaço | `InstaladorDoMotor` |

## Testes

Commit `7ae1e09`: 59 testes de interface no emulador com Android 14 e 58 de unidade, sem falhas. Nas integrações, o X-OS baixou o motor inteiro do endereço real, e o arquivo conferiu. A atualização da 0.4 para a 0.8.0 manteve os arquivos. A velocidade da rede em Configurações foi vista na versão real.

As falhas no caminho foram do roteiro: o programa inicial do emulador travado e um item fora da parte visível da lista.

## Limitações

- **Nenhum programa do Windows foi executado até agora.** A entrega prova o download e a instalação do motor, não a compatibilidade.
- O motor só existe para celulares ARM de 64 bits, então o emulador de testes não o executa por completo.
- O Wine ou Proton é baixado pelo motor, de servidores de terceiros.
- O motor traz fontes e bibliotecas da Microsoft que precisam de revisão antes de uma distribuição pública.
- O APK continua com a chave de testes.
