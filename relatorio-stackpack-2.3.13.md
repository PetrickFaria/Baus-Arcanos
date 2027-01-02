# Compatibilidade da Central Arcana com o StackPack

Validação do Baús Arcanos 2.3.13 para Minecraft Java 1.21.11, NeoForge 21.11.48 e Java 21. O teste de integração carregou o JAR compilado do Baús Arcanos e o JAR oficial do StackPack 4.0.7. O SHA-256 do StackPack foi conferido com o arquivo publicado na release.

## Limite por Shift + clique esquerdo

Cada caso partiu de 500 blocos de terra na Central e de um inventário vazio. O inventário recebeu uma pilha.

| Mochila equipada | Recebido | Restante na Central |
| --- | ---: | ---: |
| Nenhuma | 10 | 490 |
| Couro | 25 | 475 |
| Cobre | 50 | 450 |
| Ferro | 75 | 425 |
| Ouro | 100 | 400 |
| Esmeralda | 125 | 375 |
| Diamante | 150 | 350 |
| Netherita | 250 | 250 |

## Transferências e conservação

| Caso | Resultado |
| --- | --- |
| Dois cliques com Netherita e 500 blocos | O primeiro clique deixou 250 na Central e uma pilha de 250 no inventário. O segundo deixou duas pilhas de 250 no inventário e esvaziou a Central. Confirmado com cliente e servidor reais. |
| Total acima de 999 | Com 1.000 blocos, o clique na entrada virtual que mostrava 1 retirou 250 usando a mochila de Netherita. Restaram 750 no armazenamento. |
| Inventário parcialmente preenchido | Uma pilha compatível recebeu os 4 itens que faltavam antes que um slot vazio recebesse os 246 restantes. A pilha de terra com componentes diferentes ficou intacta. |
| Inventário quase cheio e cheio | Foram transferidos apenas os 3 itens que cabiam. O clique seguinte deixou a fonte intacta. |
| Itens não empilháveis | Uma espada de ferro encantada foi transferida por clique. A espada recebida e a espada que ficou na Central conservaram o encantamento. |
| Troca e retirada de mochila | A Central, ainda aberta, aplicou o limite de Couro ao substituir Netherita e o limite sem mochila ao retirar Couro. |
| Dois jogadores usando a mesma Central | Com 300 blocos na rede, dois clientes conectados à mesma Central retiraram 250 com Netherita e 50 com Cobre. Os inventários e a rede totalizaram os 300 blocos iniciais. |
| Capacidade dos baús físicos | O depósito de pérolas do End preencheu primeiro a pilha compatível até o limite externo do StackPack de 50 e colocou os 2 itens restantes no próximo slot. |
| Sem StackPack | Um clique retirou os 500 blocos da entrada virtual e os distribuiu em pilhas vanilla. Os 34 GameTests passaram também usando o JAR compilado. |

O teste de integração com StackPack passou todas as verificações. A comparação dos JARs confirmou que interfaces, texturas, contagens, modelos, receitas e protocolo de rede estão byte a byte idênticos aos da 2.3.12.

[GitHub Actions](https://github.com/PetrickFaria/Baus-Arcanos/actions/runs/53345475838) · [StackPack 4.0.7](https://github.com/PetrickFaria/Stackpack/releases/tag/v4.0.7-mc1.21.11-neoforge)
