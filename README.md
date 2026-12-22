# Baús Arcanos — 2.0.1

Minecraft Java **26.4.1**, Forge **68.0.1**, Java **25**.

A branch `26.4.1` parte do Baús Arcanos 1.2.3. A branch `main` mantém a linha de
Minecraft 1.19.2 com Forge 43.5.0 e Java 17.

Na versão 2.0.1, o menu individual do Baú Arcano exibe a contagem real de
pilhas legadas, inclusive quando excedem o limite atual de empilhamento.

## Atualizar uma cópia do mundo

1. Feche o mundo ou desligue o servidor 1.19.2. Guarde uma cópia completa da
   pasta do mundo, da lista de mods e das configurações.
2. Em uma instalação separada com Forge 68.0.1 e Java 25, abra outra cópia do
   mundo com a versão 2.0.1 e versões compatíveis dos demais mods.
3. Confira as contagens nos baús, os cinco canais do Fim e as grades da
   Central dos jogadores. Salve e reabra a cópia para confirmar a persistência.

O mod mantém os identificadores dos blocos, itens, entidades de bloco e receitas.
Ele converte os itens de NBT para Data Components ao carregar os inventários
legados e guarda as contagens de pilhas grandes separadamente. Os canais do Fim
são importados de `data/bausarcanos_ender.dat` para
`data/bausarcanos/ender.dat`. O arquivo antigo continua disponível na cópia. As
capacidades Forge serializadas na versão anterior ficam guardadas em
`minecraft:custom_data`. A interpretação desses dados depende do mod de origem.

O Stackpack para Minecraft 1.19.2 deve ficar na instalação original. A integração
opcional nesta branch depende de uma versão do Stackpack para Minecraft 26.4.1
que ofereça as interfaces esperadas.

## Compilação e testes

Use `./gradlew build` com Java 25. O JAR é gerado em
`build/libs/bausarcanos-26.4.1-2.0.1.jar`. A suíte
`./gradlew runGameTestServer` roda o Minecraft em Java 25. O ForgeGradle também
precisa detectar uma instalação do Java 8 para configurar o lançador de testes.

`python -B scripts/check_visual_invariants.py` verifica as texturas, os modelos,
a geometria das tampas e a seleção das faces emissivas. O script usa Pillow
12 e o histórico Git das versões aprovadas.

## Grade persistente e layout da Central Arcana na 1.2.3

A Central mostra o armazenamento à esquerda, a fabricação à direita e o
inventário centralizado abaixo. Os slots usam o tamanho vanilla nas escalas
de GUI que o Minecraft oferece por padrão. Os botões de ID e quantidade
mantêm as duas direções de ordenação.

Cada jogador tem uma grade por Central Arcana. Os ingredientes ficam nos
slots em que foram deixados, inclusive ao sair do mundo. Retire-os manualmente
ou use-os em uma receita. Se a Central ou seu Conector for destruído, os
ingredientes de todas as grades caem conforme a regra de drops do mundo.

O painel instalado mede 13,68 × 13,68 × 1,6 unidades. As ametistas do Conector
têm facetas mais definidas e uma máscara emissiva própria.

## Iluminação e Central Arcana na 1.2.2

O renderizador dos baús aplica iluminação máxima diretamente às gemas e runas
ao desenhá-las no mundo. Os materiais neutros continuam usando a luz do local.

A Central Arcana instalada mede 14,4 × 14,4 × 1,6 unidades de modelo. Sua margem
revela a moldura do Conector, que mantém o tamanho original. Os dois itens
ficam centralizados no inventário. A interface cinza mantém a pesquisa, a
ordenação e a fabricação manual na grade 3 × 3.

## Modelos e Stackpack na 1.2.1

Do Ferro à Netherita, os baús usam os modelos da Ametista com a paleta de cada
gema. O Fim mantém sua geometria própria. O brilho dos cristais e das runas usa
a emissividade de cada face e as máscaras transparentes das texturas. A luz
que os baús já emitiam no mundo continua com a mesma intensidade.

Com o Stackpack 1.0.16 instalado, cada baú mostra o botão original de organização.
O botão organiza todo o inventário do baú, inclusive as linhas fora da tela.
No Fim, a organização vale para o canal privado selecionado pelo jogador.
A Central Arcana usa seus próprios controles de ID e quantidade.

A integração antiga do Stackpack reconhecia uma versão específica do código de
inventário. A partir da 1.1.0, as alterações necessárias à rede de armazenamento
deixaram esse código irreconhecível para o detector antigo. Os baús agora
implementam a interface de organização do Stackpack quando ela está disponível.
As coordenadas dos slots são iguais com ou sem o Stackpack.

## Armazenamento e fabricação na 1.2.0

O **Conector Arcano** tem um encaixe de pedra na frente. Instale a **Central
Arcana** nessa face e clique no painel com o botão direito. O Conector usa
carvalho, pedra e cristais roxos. As runas ciano recebem luz no próprio material.

As receitas precisam de uma mesa de trabalho. Qualquer variedade de tábua
aceita pela tag `minecraft:planks` funciona.

| Conector | | |
|---|---|---|
| Pedra lisa | Gema de Ametista | Pedra lisa |
| Tábua | Baú comum | Tábua |
| Pedra lisa | Tábua | Pedra lisa |

| Central | | |
|---|---|---|
| Tábua | Gema de Ametista | Tábua |
| Tábua | Mesa de trabalho | Tábua |
| Tábua | Baú comum | Tábua |

A grade 3 × 3 de cada jogador usa as receitas de fabricação registradas no
Minecraft. Retire ingredientes com o cursor ou use Shift + clique direito no
estoque para preencher a grade. Clique no resultado para pegá-lo no cursor e
depositá-lo na rede. Shift + clique no resultado fabrica enquanto houver
ingredientes e espaço no inventário do jogador.

Pesquise por ID ou pelo nome do item. Clique em **ID** ou **Qtd** para escolher
o critério de ordenação e clique de novo para inverter a ordem. Use a roda ou
a barra lateral para percorrer a lista.

A rede percorre apenas baús que se tocam por uma face e estão dentro da caixa
de 15 × 15 × 15 centrada no conector. A central lista somente baús em chunks
carregados. Vários baús Ender no mesmo canal contam como um único inventário
privado do jogador atual. Canais diferentes entram separadamente.

Com o cursor vazio, clique para retirar até uma pilha ou clique direito para
retirar metade dessa quantidade. Com um item no cursor, clique na grade para
depositar a pilha ou clique direito para depositar uma unidade. Use Shift +
clique para transferir entre a rede e o inventário. Cada entrada mostra até
999, com o restante em novas entradas. Os itens ficam nos baús, e o servidor
usa os limites de pilha e de inventário em vigor para calcular cada operação.

## Novidades da 1.0.13

Os sete PNGs aprovados de 64 × 64 pixels são usados diretamente. Todas as
gemas têm oito pontas, inclusive a Ametista. O Fim tem corpo verde-escuro e
olho central com pupila vertical.

## Novidades da 1.0.12

As sete gemas vêm da imagem aprovada. Cada item usa um PNG de 96 × 96 pixels
com transparência. A Gema do Fim tem o corpo verde-escuro e mantém as cores
do olho da referência.

## Novidades da 1.0.11

Sete texturas de 128 × 128 pixels combinam pontas mais finas, facetas em
camadas e um reflexo em losango no centro. A Gema do Fim tem um olho próprio
sobre a estrela de oito pontas. A Ametista tem quatro pontas.

## Novidades da 1.0.10

As gemas têm arestas afiadas e faces planas em texturas de 32 × 32 pixels.
Seis variações usam a mesma matriz de facetas de oito pontas. A paleta do Fim
forma o olho no centro, e a Ametista tem quatro pontas.

## Novidades da 1.0.9

A Gema do Fim recuperou o olho com pupila vertical no centro da estrela de oito
pontas. O olho faz parte da textura.

## Novidades da 1.0.8

Ferro, Ouro, Esmeralda, Diamante, Netherita e Fim compartilham uma estrela
de oito pontas. Cada variação usa sua própria paleta na mesma distribuição
de facetas. A Ametista tem quatro pontas e mantém a paleta roxa. Todas usam
texturas de 32 × 32 com fundo transparente e reflexos desenhados nas facetas.

## Novidades da 1.0.7

Os oito itens de baú usam as proporções do baú comum na mão principal e na
secundária, em primeira e terceira pessoa. As quatro poses ficam nos arquivos
`models/item/bau_*.json`. O modelo pai continua definindo a aparência no
inventário e no chão. Os modelos e as texturas dos blocos permanecem intactos.

No Minecraft 1.19.2 a fechadura do item vanilla aponta para o sul e a dos
Baús Arcanos aponta para o norte. A rotação de 135° compensa os 180° de
diferença em relação aos 315° do item vanilla. O jogo espelha a pose na
mão esquerda. A escala vertical usa o fator 14/14,5 para alinhar as duas caixas.
O ajuste de translação mantém a base na mesma posição ao redor do pivô central,
inclusive com a inclinação de 75° em terceira pessoa. Os relevos da gema e
da fechadura preservam suas formas originais.

Na 1.0.7, as gemas receberam silhuetas individuais. O desenho usava uma grade
de 16 × 16 células, cada uma com 2 × 2 pixels da mesma cor na textura de 32 × 32.
A Gema do Fim tinha um olho e a de Ouro mantinha a estrela de quatro pontas.

## Novidades da 1.0.6

Atualização visual sobre a 1.0.5 (`6e373d6`). Os oito baús mantêm as cores e o
acabamento dos cristais. Cada lateral tem uma runa própria. O corpo e a tampa
usam 15 a 18 peças por baú fechado. A fechadura acompanha a tampa e a cavidade
interna é delimitada pelos painéis e pelos quatro pilares. O encaixe do Vazio
permanece sem gema frontal e sem emissão. O Fim mantém o olho e o verde-escuro.

| Variante | Detalhe da gema | Runa lateral |
|---|---|---|
| Vazio | Relevo superior inativo | Contorno oco |
| Base | Ametista em losango | Losango com núcleo |
| Ferro | Corte horizontal prateado | Duas travessas |
| Ouro | Plaqueta dourada | Coroa |
| Esmeralda | Prisma verde vertical | Arco |
| Diamante | Losango ciano largo | Diamante lapidado |
| Netherita | Placa larga de tom acobreado | Traços cruzados |
| Fim | Olho verde com pupila em relevo | Olho estilizado |

## Conteúdo

Sete itens: Gemas de Ametista, Ferro, Ouro, Esmeralda, Diamante, Netherita e do Fim.
Oito blocos independentes no registro e na aba criativa:

| Baú | Linhas × colunas | Slots | Gema | Luz |
|---|---:|---:|---|---:|
| Vazio | 1 × 9 | 9 | Nenhuma | 0 |
| Base | 3 × 9 | 27 | Ametista | 10 |
| Ferro | 5 × 9 | 45 | Ferro | 10 |
| Ouro | 7 × 9 | 63 | Ouro | 10 |
| Esmeralda | 9 × 9 | 81 | Esmeralda | 10 |
| Diamante | 11 × 9 | 99 | Diamante | 10 |
| Netherita | 15 × 9 | 135 | Netherita | 10 |
| Fim | 9 × 9 | 81 por canal | Fim | 10 |

## Instalar

Copie o **JAR reobfuscado** para a pasta `mods` da instalação Minecraft 1.19.2 com Forge.
Instale no cliente e no servidor. O ZIP de fontes não é um mod instalável.

## Usar e trocar a gema

Abra com o botão direito. O encaixe central superior contém a gema do baú.
- Clique esquerdo com cursor vazio para retirar a gema.
- Clique esquerdo segurando outra gema para realizar a troca diretamente.
- Shift + clique em uma gema no inventário também realiza a troca.
- Shift + clique no encaixe retira a gema para o inventário, se houver espaço.
- Trocas inválidas exibem exatamente **“Ação Indisponível”**.

Uma redução é aceita somente quando a quantidade de pilhas ocupadas cabe na nova capacidade.
As pilhas são compactadas em ordem, sem fundir quantidades ou apagar itens. Uma pilha de 64
ocupa um slot. Dez pilhas impedem retirar a gema para o Vazio, mas permitem trocar por Ferro
ou superior. Gemas empilhadas consomem somente uma unidade; a anterior retorna ao cursor
ou ao inventário. Troca pelo mesmo tipo não altera a capacidade.

O bloco preserva sua entidade e seu inventário durante a troca. O estado `tier` controla
aparência, capacidade e luz. A coleta e os drops retornam o item do tipo **atual**, mesmo
quando ele foi originalmente colocado como outro tipo. A gema já está incorporada ao item
do baú: quebrá-lo devolve um baú desse tipo, sem uma segunda gema separada.

## Fim

O botão inferior mede **27 × 27 px**, 50% maior que o espaço de um slot (18 × 18 px), e
mostra de um a cinco olhos. Clique para alternar `1 → 2 → 3 → 4 → 5 → 1`.

Cada jogador tem cinco canais persistentes, separados por UUID, seguindo a privacidade
do baú do Ender vanilla. Baús com o mesmo número dão acesso ao mesmo canal **para aquele
jogador**, inclusive entre dimensões. Jogadores diferentes têm inventários diferentes.
A seleção do canal pertence ao bloco e é vista por quem o abre.

Converter entre armazenamento local e Ender exige que o inventário local e o canal Ender
atualmente acessado estejam vazios. Os demais canais continuam salvos. Isso evita transferências
implícitas entre um baú físico e o inventário pessoal. Quebrar um baú Ender não derruba seus
itens compartilhados; outro baú Ender permite acessá-los novamente. Funis não acessam Ender.

## Interface e modelos

Interface com os painéis e slots da textura vanilla. Até nove linhas aparecem de uma vez,
com barra de rolagem à direita para as linhas restantes. Em janelas pequenas, a área visível
se adapta e também permite rolar baús menores. Inventário do jogador permanece fixo abaixo.
Use roda do mouse ou arraste a barra; Shift + clique pode usar toda a capacidade.

Modelos JSON com estrutura compartilhada, painéis escuros, suportes metálicos, bordas douradas,
faixas coloridas embutidas e encaixe frontal em relevo. As texturas pixel art foram feitas para o jogo
inspiradas nos conceitos anexados. O Vazio não tem gema frontal; o Ender tem olho na gema.
Tampa, faixas e gema frontal se movimentam juntas na abertura. Os baús não se juntam em duplos.
Abertura e fechamento têm som, obstrução sólida acima impede abrir, funis funcionam nos
modelos locais, e os inventários locais emitem sinal para comparadores.

## Compilar

Com JDK 17, execute na raiz:

```sh
./gradlew build
```

No Windows:

```bat
gradlew.bat build
```

O JAR fica em `build/libs/bausarcanos-1.2.3.jar`.
O projeto inclui Gradle Wrapper 8.8 e workflow GitHub Actions. A primeira compilação baixa
ForgeGradle e Minecraft. Nenhuma dependência de outro mod é necessária.

## Testes

```sh
./gradlew runGameTestServer
```

Para exercitar a integração, aponte para o diretório que contém o arquivo
original `stackpack-1.0.16.jar`. O ForgeGradle adapta o JAR para o ambiente de
desenvolvimento em seu cache. O JAR original permanece intacto.

```sh
./gradlew runGameTestServer -x downloadAssets -PstackpackDirectory=/caminho/para/o/diretorio
```

O teste de integração usa o reconhecimento e a organização reais do Stackpack
nos oito baús. Ele verifica as coordenadas dos slots, a consolidação das pilhas
nas linhas fora da tela, os itens com nomes personalizados e o isolamento dos
canais do Fim.

Os testes verificam recusa de redução com excesso de pilhas, compactação do último slot,
troca atômica de gemas, isolamento e persistência dos canais Ender e acesso ao slot 135
via rolagem. A validação gráfica final deve ser feita no Minecraft com sua escala de GUI
e eventuais pacotes de recursos.

### Modelos e testes visuais

Com Python 3.10+ e Pillow recente, `python3 scripts/chest_models.py` gera os 24
JSONs de bloco e as oito folhas de textura RGB de 32 × 32. Os PNGs das gemas
da 1.0.13 já estão versionados. Para testar, use um clone com o histórico
completo e execute após a compilação com Java 17 em Linux.

```sh
python3 -B scripts/check_visual_invariants.py
python3 scripts/check_eye_pixels.py
python3 scripts/run_visual_model_test.py
```

O teste de itens compara as poses com o modelo de baú do cliente Minecraft
1.19.2 usando as matrizes do jogo. O teste dos sprites verifica a resolução,
a transparência e a silhueta compartilhada de oito pontas. Passe
`--sprites-zip caminho/para/gemas.zip` para comparar os arquivos byte por byte.
O teste geométrico verifica os contatos entre volumes, as faces nas junções,
a folga entre a tampa e a borda e a trajetória até 90°. O teste de materiais
verifica as chamadas de renderização vanilla e Forge. A luz máxima continua
restrita ao material das gemas ativas. As runas e os frisos usam luz ambiente.

## Alterações da versão 1.0.1

Cinco correções sobre a fonte 1.0.0 entregue nesta conversa:

- Sinal positivo da rotação X da tampa, pivô na borda traseira e mesma interpolação suave.
- Emissão real 10 para sete variantes e 0 para Vazio, controlada pelo estado atual da gema.
- Renderização full-bright somente nos materiais coloridos (e parte clara do olho Ender).
  Metais, dourado estrutural e Vazio mantêm iluminação normal. Não exige shaders nem altera
  as texturas ou a geometria. A seleção de quads é refeita quando os modelos são recarregados.
- Um olho preservado; nos demais estados, olhos pequenos nos cantos e o quinto no centro.
  Botão mantém 27 × 27 pixels e os pacotes de seleção de canal permanecem inalterados.
- Trilho cinza chanfrado e indicador mecânico de 18 pixels com ranhuras horizontais. A posição
  e a área de clique permanecem à direita. O arraste usa as mesmas medidas do novo indicador.

Receitas, modelos, texturas, capacidades, inventários, regras de gema, sons, funis e canais
pessoais Ender permanecem byte a byte iguais à fonte 1.0.0, salvo a emissão em ArcaneBlock.

## Validação da versão 1.0.1

Os cinco testes originais de inventário foram mantidos. Foram adicionados cinco testes:
valores de luz e troca de gema/persistência, propagação da luz no motor nativo e abertura,
ciclo dos canais preservando itens, limites da interface e direção matemática da tampa.
A verificação `python scripts/check_visual_invariants.py` também confere os arquivos
protegidos e a trajetória amostrada dos modelos contra o corpo sólido e suportes. Os
pequenos contatos entre encaixe frontal e frisos do modelo aprovado não são remodelados.

A interface, a renderização full-bright e a animação devem ser conferidas no cliente
Minecraft. A inspeção de ícones/barra fora do jogo e os testes matemáticos não substituem
essa validação gráfica. Nenhum pacote de shaders é necessário para o brilho.

## Histórico local da versão 1.0.1

A fonte recebida não possuía Git nem remoto. O commit inicial em `main` registra essa
fonte 1.0.0 sem recriá-la. As correções estão na branch `fix/v1.0.1-five-corrections`.
Não há repositório GitHub de Baús Arcanos acessível/configurado; nenhum arquivo foi
publicado em Residências dos Aldeões. Para enviar esta branch é necessário informar
o repositório específico de Baús Arcanos e disponibilizar acesso.

## Três correções visuais da versão 1.0.2

Base: branch `fix/v1.0.1-five-corrections`, commit `31fccbb66d59f269e08b294bfbbc374db15fa268`.
Nova branch local: `fix/v1.0.2-three-visual-corrections`.

1. A seleção de faces agora cobre a assinatura de cinco argumentos `getQuads` usada
   pelo Forge, além da assinatura vanilla. O wrapper anterior delegava essa chamada
   ao modelo completo. Somente o material `accent_<variante>` participa da passagem
   full-bright. Metal, painel, preto, moldura dourada e a região clara neutra do olho
   continuam na passagem normal. Vazio não recebe full-bright.
2. Os ícones múltiplos passam de 7 para 8 pixels e o ícone único de 16 para 18 pixels,
   mantendo exatamente os centros anteriores. Botão continua 27 × 27 pixels. Os
   ícones não se sobrepõem, e seleção, pacotes e armazenamento dos canais não mudam.
3. Os oito corpos recebem uma cavidade de 3,48 unidades (na escala de 16 por bloco),
   com bordas de 0,75 unidade e fundo escuro neutro. As cinco faces externas do corpo
   central, todas as demais peças externas, as tampas e as texturas permanecem iguais.
   O topo interno fica 0,02 unidade abaixo da parte inferior da tampa fechada para
   impedir coincidência das superfícies. Os modelos de item reproduzem essa mudança.

### Verificações desta versão

- Compilação/reobfuscação com Forge 43.5.0 e Java 17 concluída.
- Dez GameTests aprovados, incluindo luz, inventários, canais e posições dos olhos.
- `python scripts/run_visual_model_test.py`: 224 chamadas reais às assinaturas de
  renderização, separação sem faces duplicadas, materiais neutros excluídos, Vazio
  excluído; os 16 JSONs novos também são lidos pelo parser Minecraft.
- `python scripts/check_visual_invariants.py`: preservação de sistemas/recursos e
  alterações restritas ao interior; verificação das bordas, folga da tampa, faces
  coplanares e trajetória amostrada da tampa contra corpo sólido/suportes.

Não foi executado um cliente gráfico Minecraft. Conferir no jogo: brilho localizado
sob diferentes iluminações, legibilidade dos olhos, cavidade interna e ausência de
artefatos visuais durante a abertura nas quatro orientações. Os testes de geometria
por amostragem e o parser não substituem a inspeção do desenho final.

O repositório permanece local, sem remoto de Baús Arcanos configurado. Nenhuma alteração
foi enviada ao repositório de Residências dos Aldeões.

## Seis alterações da versão 1.0.3

Base: `fix/v1.0.2-three-visual-corrections`, commit
`e7e84ac9508896e355381bbd8214e3be1ee08124`.
Branch local desta atualização: `fix/v1.0.3-six-corrections`.

1. O painel vanilla se estende até sua largura total de 194 pixels, envolvendo a barra
   já aprovada. O desenho do trilho/indicador, os slots, a roda e o arraste não mudam.
2. Somente a gema do slot superior central das receitas de Ouro, Esmeralda, Diamante e
   Netherita é substituída, respectivamente, por Ferro, Ouro, Esmeralda e Diamante. As
   demais posições, receitas de baús e receitas de Ametista, Ferro e Fim ficam iguais.
3. Vazio recebe as mesmas duas peças facetadas superiores das outras tampas, utilizando
   seu material escuro existente. Não ganha gema frontal nem brilho próprio; luz continua 0.
4. Nome exibido passa a **Baú Arcano (Fim)**. IDs de bloco e item **bausarcanos:bau_ender**
   são preservados, assim como o estado `ender`, tipo da entidade, receitas, modelos e
   chave de dados `bausarcanos_ender`. Não há necessidade de destruir/recolocar baús
   existentes nem de migrar os inventários pessoais.
5. O título usa `(imageWidth - font.width(heading))/2`, considerando o painel completo.
   Fonte, cor e altura do texto, slot da gema e inventário do jogador não mudam.
6. Botão de 27 × 27 pixels e área clicável permanecem iguais. Layout adaptativo: um
   olho de 23 px; dois olhos de 11 px numa linha central; três de 11 px num triângulo
   para baixo; quatro de 11 px em 2 × 2; cinco de 10 px nos cantos e no centro. As
   margens transparentes da textura permitem ícones maiores sem sobrepor seus pixels
   visíveis. Cada escala é uniforme, preservando a proporção do item.

### Verificações desta versão

- Build e reobfuscação com Minecraft 1.19.2 / Forge 43.5.0 / Java 17 concluídos.
- **12 GameTests aprovados**, incluindo as sete receitas de gemas, rejeição das quatro
  receitas antigas substituídas, IDs de registro, posições e limites dos ícones,
  centralização dos títulos, luz, inventários, rolagem, canais e persistência.
- Parser Minecraft aceita todos os 24 modelos body/full/lid das oito variantes.
- Regressão de brilho: 224 chamadas dos caminhos vanilla/Forge, mantendo seleção local.
- Verificação estática de recursos e código: exatamente quatro receitas, duas traduções
  e dois modelos do Vazio alterados. Funções de entrada/rolagem, design do indicador,
  inventários, renderizador emissivo, luz e animação permanecem intactos.
- Trajetória da tampa testada por amostragem em 1..90 graus (2.227.500 pontos), incluindo
  o novo relevo superior do Vazio.
- `python scripts/check_eye_pixels.py`: máscaras alpha reais do item vanilla verificadas
  nas escalas de GUI 1..4, com três alinhamentos de pixels, sem sobreposição visível.
  Os cinco estados também foram inspecionados numa prévia fora do cliente Minecraft.

Não foi executado um cliente gráfico Minecraft. Verificar no jogo a integração visual
  da barra, os títulos em sua escala de GUI, a aparência/tamanho dos olhos e a gema
  apagada do Vazio durante a abertura. Testes matemáticos/prévias não substituem essa
  inspeção final. O repositório continua local, sem remoto GitHub configurado.
