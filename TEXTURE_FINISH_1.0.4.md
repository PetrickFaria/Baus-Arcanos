# Baús Arcanos 1.0.4 — acabamento das texturas

Base recuperada: versão 1.0.3, branch `fix/v1.0.3-six-corrections`,
commit `d46774a7efa67291563cf77fd2c540a38fb632cd`.
Branch de trabalho: `fix/v1.0.4-accent-finish`.

## Alteração visual

Somente sete texturas em `src/main/resources/assets/bausarcanos/textures/block/`:

- `accent_base.png`
- `accent_ferro.png`
- `accent_ouro.png`
- `accent_diamante.png`
- `accent_esmeralda.png`
- `accent_ender.png` (material do Baú Arcano (Fim), sem renomeação)
- `accent_netherita.png`

Reflexos em faixas discretas e sombras graduadas por pequenos degraus de cor
foram aplicados dentro das facetas existentes. Os metais usam variações mais
contidas. Nenhum ruído aleatório novo foi aplicado. Os sete arquivos continuam
em RGB, 32 × 32 pixels, sem suavização, desfoque ou mudança de resolução.

Os pixels das bordas externas e das divisões das facetas foram preservados.
O Vazio foi mantido integralmente, inclusive `accent_vazio.png`.
Todas as outras texturas, os modelos e UVs, as gemas como itens, os registros,
os idiomas, as receitas e todos os arquivos Java são idênticos à versão 1.0.3.
O emissivo continua selecionando exclusivamente o sprite `accent_<variante>`
das sete variantes autorizadas; não há máscara emissiva PNG separada.
Não houve alteração na luz ambiental, na animação, na interface ou no inventário.

## Arquivos de apoio

- `gradle.properties`: versão sequencial 1.0.4.
- `scripts/refine_accent_textures.py`: reprodução determinística a partir do commit original.
- `scripts/check_texture_finish.py`: comparação dos recursos protegidos e das regiões/paletas modificadas.
- `scripts/check_visual_invariants.py`: preserva as verificações anteriores e delega a validação das sete texturas ao novo teste.
- Este relatório.

## Validação

- Comparação visual das oito texturas antes/depois, ampliadas somente para inspeção com nearest-neighbor.
- Comparação byte a byte de todos os arquivos Java, modelos/UVs, recursos de inventários,
  receitas, nomes, texturas neutras e Vazio contra o commit original: aprovada.
- Verificação dos sete PNGs: 170 a 230 pixels internos alterados por textura;
  bordas e divisões preservadas; variação máxima de 12 por canal RGB: aprovada.
- Teste anterior das tampas: oito variantes, abertura de 1° a 90°,
  2.227.500 pontos amostrados contra corpo e suportes: aprovado.
- Gradle `build` com Java 17.0.20, Minecraft 1.19.2 e Forge 43.5.0: aprovado.
- 24 modelos lidos pelo parser do Minecraft e 224 chamadas reais dos métodos
  vanilla/Forge de seleção de faces emissivas: aprovados.
- Cinco estados dos olhos, máscaras alpha vanilla, escalas de GUI 1 a 4 e
  três alinhamentos de pixels: aprovados.
- JAR: integridade, versão 1.0.4, bytecode Java 17 e inclusão dos PNGs finais
  conferidos; modelos/UVs e receitas idênticos ao JAR original 1.0.3.
- Servidor real Forge `runGameTestServer -x downloadAssets`: todos os 12 testes
  obrigatórios aprovados, encerramento normal e `BUILD SUCCESSFUL`.
  Incluem inventários, redução de capacidade, troca atômica de gemas,
  persistência/isolamento dos canais, rolagem, iluminação, animação,
  disposição dos olhos, receitas e compatibilidade dos identificadores.

O bundle original não possui um remoto GitHub configurado: o `origin` é o próprio
arquivo `.bundle`. A conexão GitHub desta sessão não disponibiliza um repositório
do Baús Arcanos. Por isso não é possível publicar o commit nem executar GitHub
Actions sem o repositório correto disponível. O workflow original foi preservado.

A inspeção das texturas e os testes matemáticos não substituem a avaliação dos
oito baús abertos/fechados em um cliente Minecraft. Essa validação visual final
deve ser feita no jogo, em especial nas escalas de interface e no conjunto de
mods/resource packs utilizado pelo jogador.
