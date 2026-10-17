# Baús Arcanos 1.0.5 — ferro trabalhado e verde-escuro do Fim

Base aprovada: versão 1.0.4, branch `fix/v1.0.4-accent-finish`, commit
`2b0812d75847aa298c2d6cb13be7c12626505610`.
Branch de trabalho: `fix/v1.0.5-metal-fim-finish`.

## Quatro texturas modificadas

Todas estão em `src/main/resources/assets/bausarcanos/textures/block/`,
mantendo RGB e a resolução original de 32 × 32 pixels.

| Arquivo | Alteração |
| --- | --- |
| `metal.png` | Ferro claro: reflexos amplos em pequenos degraus tonais, discretas marcas de polimento e sombras internas. |
| `panel.png` | Painéis cinzas: iluminação mais definida em cada faixa, preservando as seis linhas originais de separação. |
| `dark.png` | Ferro sombreado: variações de superfície com reflexos de menor intensidade, mantendo a identidade escura. |
| `accent_ender.png` | Apenas o material verde do Fim recebe a nova paleta de verde-escuro. |

Os três materiais estruturais são compartilhados pelos oito baús. A comparação
dos modelos confirmou seu uso em Base, Ferro, Ouro, Diamante, Esmeralda, Fim,
Netherita e Vazio. Não houve necessidade de duplicar texturas ou alterar modelos.

## Acabamento metálico

As variações novas foram desenhadas na grade original, com reflexos discretos,
transições em pequenos degraus e traços curtos de polimento. O granulado anterior
foi controlado para não transformar o ferro em uma superfície excessivamente
ruidosa. Não foram criados rebites, molduras, placas, separações ou ornamentos.
Não houve desfoque, interpolação, antialiasing, alteração de resolução, ferrugem
ou desgaste. Os dois pixels externos de cada textura estrutural e as linhas de
separação dos painéis foram preservados integralmente.

| Material | Tons RGB distintos: antes → depois | Luminosidade média: antes → depois |
| --- | --- | --- |
| Ferro claro | 20 → 36 | 119,8 → 121,7 |
| Painéis | 19 → 36 | 62,8 → 64,1 |
| Ferro sombreado | 20 → 26 | 35,6 → 36,4 |

As alterações metálicas mudam somente a luminosidade de cada pixel, preservando
as diferenças entre seus canais RGB. O ferro sombreado não foi convertido em
ferro-claro. A textura decorativa `accent_vazio.png` permanece idêntica à 1.0.4,
e o Vazio recebe o novo acabamento somente nos materiais estruturais compartilhados.

## Verde do Fim e preservação das cores aprovadas

A base verde do Fim passou de RGB (23, 202, 137) para (23, 107, 58), `#176B3A`.
A paleta usa sombras próximas de `#0B3D24` e reflexos próximos de `#299653`.
Os 39 tons originais permanecem distintos, com a mesma ordem de luminosidade e
exatamente a mesma distribuição dos pixels. As facetas e os pequenos detalhes
aprovados na 1.0.4 foram preservados por uma substituição de paleta consistente.
Todos os pixels do material novo têm luminosidade inferior à versão anterior.

Nenhuma outra textura colorida foi modificada. Permanecem idênticos os materiais
de Base, Ferro, Ouro, Diamante, Esmeralda e Netherita, os contornos `black.png`,
as molduras `gold.png`, o material claro do olho `eye_white.png` e as gemas como itens.
O nome e o identificador interno do Fim não foram alterados.

## Emissivo, geometria e funcionalidades

Não existe máscara emissiva PNG separada: o renderizador seleciona os materiais
`accent_<variante>` autorizados. Todos os arquivos Java e todos os modelos/UVs
permanecem byte a byte idênticos à 1.0.4. Os metais continuam recebendo iluminação
normal do ambiente. O verde do Fim usa a mesma seleção emissiva anterior, sem
aumento de intensidade para compensar a nova cor. A emissão dos blocos continua
0 no Vazio e 10 nas outras variantes.

Inventários, capacidades, receitas, canais, animações, pivôs, sons, colisões,
interfaces, registros e persistência não foram alterados.

## Validações efetivamente executadas

- Build Gradle com Java 17.0.20, Minecraft 1.19.2 e Forge 43.5.0: aprovado.
- Auditoria do JAR: apenas os quatro PNGs e os metadados de versão/manifesto
  diferem da 1.0.4. Todos os 22 arquivos `.class` são idênticos, com bytecode Java 17;
  os modelos, UVs, receitas, nomes, interfaces e demais recursos também são idênticos.
- Auditoria de escopo e pixels: aprovada; verifica resolução, regiões autorizadas,
  bordas, separações, identidade dos cinzas, ordem dos tons do Fim, preservação dos
  outros acentos e uso dos materiais nos oito baús.
- Regressão anterior do acabamento colorido: preservada e validada no snapshot
  aprovado da 1.0.4, com auditoria adicional dos arquivos atuais contra esse snapshot.
- Todos os 12 GameTests obrigatórios: aprovados no servidor real Forge, com
  encerramento normal, código de saída 0 e `BUILD SUCCESSFUL`.
- Modelos/tampas: oito variantes, abertura de 1° a 90° e 2.227.500 pontos amostrados
  contra corpo e suportes: aprovado, sem novas interseções.
- 24 modelos lidos pelo parser do Minecraft e 224 chamadas reais dos métodos
  vanilla/Forge de seleção de materiais emissivos: aprovados.
- Cinco estados dos olhos com máscaras alpha vanilla, escalas de GUI 1 a 4 e
  três alinhamentos de pixels: aprovados.
- Comparação visual das quatro texturas antes/depois, ampliadas por nearest-neighbor
  somente no arquivo de inspeção. Os arquivos utilizados pelo jogo continuam 32 × 32.

## Arquivos de apoio

- `gradle.properties`: versão sequencial 1.0.5.
- `scripts/refine_metal_fim_textures.py`: reprodução determinística a partir da 1.0.4.
- `scripts/check_metal_finish.py`: auditoria de escopo, pixels, paleta e materiais.
- `scripts/check_texture_finish.py`: preserva a regressão anterior e integra a nova auditoria.
- `scripts/check_visual_invariants.py`: mantém as verificações anteriores de geometria
  e animação, com validação explícita das quatro texturas autorizadas.
- Este relatório.

## Limitações

A conexão GitHub desta sessão disponibiliza Residências dos Aldeões e Fornalhas
Tech, mas não o repositório do Baús Arcanos. O `origin` desta cópia aponta para o
bundle recuperado, não para um remoto GitHub. O commit é local e o GitHub Actions
não pôde ser executado. O workflow anterior foi preservado. Para publicar o commit
e executar o Actions, é necessário disponibilizar o repositório correto.

Não foi aberto um cliente gráfico do Minecraft. A avaliação visual final dos
oito baús fechados e abertos, sob a iluminação do mundo do jogador, permanece
manual. O comparativo entregue mostra os próprios PNGs, não capturas do jogo.
