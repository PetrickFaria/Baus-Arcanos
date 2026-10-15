# Baús Arcanos — 1.0.0

Minecraft Java **1.19.2**, Forge **43.5.0**, Java **17**.
Compatibilidade declarada: Forge `[43.3.0,44.0.0)`; a compilação usa 43.5.0.

## Conteúdo

Sete itens: Gemas de Ametista, Ferro, Ouro, Esmeralda, Diamante, Netherita e do Fim.
Oito blocos independentes no registro e na aba criativa:

| Baú | Linhas × colunas | Slots | Gema | Luz |
|---|---:|---:|---|---:|
| Vazio | 1 × 9 | 9 | Nenhuma | 0 |
| Base | 3 × 9 | 27 | Ametista | 5 |
| Ferro | 5 × 9 | 45 | Ferro | 5 |
| Ouro | 7 × 9 | 63 | Ouro | 5 |
| Esmeralda | 9 × 9 | 81 | Esmeralda | 5 |
| Diamante | 11 × 9 | 99 | Diamante | 5 |
| Netherita | 15 × 9 | 135 | Netherita | 5 |
| Ender | 9 × 9 | 81 por canal | Fim | 5 |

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

O JAR fica em `build/libs/bausarcanos-1.0.0.jar`.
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

## Validação desta entrega

Compilado e reobfuscado com Java 17 e Forge 43.5.0. Os cinco GameTests passaram
em servidor Forge. Todos os 80 arquivos JSON e referências de textura foram verificados.
O servidor de testes foi executado sem o download de sons/traduções do cliente, bloqueado
neste ambiente. A interface, texturas e animação não foram testadas em um cliente Minecraft.
