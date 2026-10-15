# Baús Arcanos — 1.0.1

Minecraft Java **1.19.2**, Forge **43.5.0**, Java **17**.
Compatibilidade declarada: Forge `[43.3.0,44.0.0)`; a compilação usa 43.5.0.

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
| Ender | 9 × 9 | 81 por canal | Fim | 10 |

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

## Ender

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
faixas coloridas em relevo e encaixe frontal. As texturas pixel art foram feitas para o jogo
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

O JAR fica em `build/libs/bausarcanos-1.0.1.jar`.
O projeto inclui Gradle Wrapper 8.8 e workflow GitHub Actions. A primeira compilação baixa
ForgeGradle e Minecraft. Nenhuma dependência de outro mod é necessária.

## Testes

```sh
./gradlew runGameTestServer
```

Os testes verificam recusa de redução com excesso de pilhas, compactação do último slot,
troca atômica de gemas, isolamento e persistência dos canais Ender e acesso ao slot 135
via rolagem. A validação gráfica final deve ser feita no Minecraft com sua escala de GUI
e eventuais pacotes de recursos.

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

## Validação

Os cinco testes originais de inventário foram mantidos. Foram adicionados cinco testes:
valores de luz e troca de gema/persistência, propagação da luz no motor nativo e abertura,
ciclo dos canais preservando itens, limites da interface e direção matemática da tampa.
A verificação `python scripts/check_visual_invariants.py` também confere os arquivos
protegidos e a trajetória amostrada dos modelos contra o corpo sólido e suportes. Os
pequenos contatos entre encaixe frontal e frisos do modelo aprovado não são remodelados.

A interface, a renderização full-bright e a animação devem ser conferidas no cliente
Minecraft. A inspeção de ícones/barra fora do jogo e os testes matemáticos não substituem
essa validação gráfica. Nenhum pacote de shaders é necessário para o brilho.

## Histórico local

A fonte recebida não possuía Git nem remoto. O commit inicial em `main` registra essa
fonte 1.0.0 sem recriá-la. As correções estão na branch `fix/v1.0.1-five-corrections`.
Não há repositório GitHub de Baús Arcanos acessível/configurado; nenhum arquivo foi
publicado em Residências dos Aldeões. Para enviar esta branch é necessário informar
o repositório específico de Baús Arcanos e disponibilizar acesso.
