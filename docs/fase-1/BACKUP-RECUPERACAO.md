# Backup e recuperação

Fica em Configurações, Backup. Você escolhe o lugar no seletor do Android: memória do celular, cartão ou nuvem.

| Tipo de dado | Entra? |
| --- | --- |
| Arquivos da pasta do X-OS | Sim |
| Configurações, atalhos, ícones e papel de parede | Sim |
| Favoritos, histórico do navegador e anotações dos programas do Windows | Sim |
| Textos abertos e não salvos | Sim, voltam em Rascunhos |
| Lixeira e logins dos sites | Não |
| Arquivos da memória do celular | Não. Eles não são apagados com o X-OS |
| Dados do Termux e do Winlator | Não. Cada um tem o próprio backup |

## Garantias

- O arquivo é um ZIP comum. O X-OS o lê de volta logo após gravar e só então diz que deu certo.
- Cada arquivo tem uma impressão digital (SHA-256). Se um byte mudar, o backup é recusado inteiro.
- Restaurar **nunca apaga nem substitui arquivos**. Se já existe um diferente com o mesmo nome, o do backup entra com outro nome.
- As configurações atuais são trocadas pelas do backup. Se elas vierem estragadas, as atuais voltam.

## Teste feito

No emulador, com o aplicativo real: criar arquivos e configurações, fazer o backup, apagar tudo, restaurar pela tela e comparar byte a byte. Também foram recusados backups cortados, alterados, sem manifesto e com nomes que tentam sair da pasta.

**Não testado:** o seletor de arquivos do Android e o Google Drive, que dependem do seu celular.

## Rotina recomendada

1. Faça um backup por semana e sempre antes de atualizar ou desinstalar.
2. Guarde uma cópia fora do celular.
3. O arquivo não é criptografado: não o deixe em lugar público.
