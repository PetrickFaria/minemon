# Minemon 2.24 · Zapdos e Mewtwo

A base da revisão é o commit `4374cec9769d4adfa5d5c856e98f4915cf020b95`, na branch `port/minemon-1.21.11-neoforge`. Os cenários foram executados no Minecraft Java 1.21.11 com NeoForge 21.11.48, Java 21 e GeckoLib 5.4.7.

## Referência e arquivos

O Ceruledge tem 72 ossos. Os braços e as lâminas respondem à rotação do peito e do tronco. A caminhada tem 64 valores com chave, dos quais 20 têm interpolação Catmull–Rom no arquivo de origem. O ataque de três segundos tem 451 valores, incluindo 64 com Catmull–Rom. O cliente Minemon toca os recursos adaptados ao GeckoLib. Na gravação anterior à edição, a caminhada manteve o balanço das lâminas ao mudar o apoio e o golpe foi seguido por uma recuperação visível. Esses princípios orientaram a revisão das duas espécies.

O Zapdos e o Mewtwo usam rigs com 134 e 110 ossos, respectivamente. A comparação com os recursos locais extraídos do Cobblemon NeoForge 1.8.4 mostrou que os modelos e as texturas normais são idênticos aos arquivos aprovados. O conjunto de animações do Zapdos também é equivalente no JSON. As quatro diferenças nas poses do Mewtwo se concentram no `locator_item`. A atualização mantém os recursos e os avisos do Cobblemon Assets sob CC BY-NC 3.0. O gerador do Minemon acrescenta trilhas próprias aos rigs locais.

## Alterações por espécie

| Estado | Zapdos antes | Zapdos na 2.24 |
| --- | --- | --- |
| Voo parado e normal | Poses de voo com oscilação nas juntas das asas | Passada da asa em ritmos diferentes, defasagem entre ombro e ponta, compensação de tronco e cauda e inclinação ao virar |
| Voo rápido | Variação genérica da pose de voo | Perfil aerodinâmico com menor amplitude na raiz, maior flexão distal e cadência própria |
| Repouso e sono | Poses dobradas derivadas do repouso terrestre | Respiração e ajustes suaves da cabeça, das asas recolhidas e da cauda |
| Ataque | Movimento de ataque genérico | Sequência de preparação, extensão do pescoço, abertura do bico, batida das asas e recuperação |

| Estado | Mewtwo antes | Mewtwo na 2.24 |
| --- | --- | --- |
| Repouso | Pose terrestre quase estática | Respiração no tronco, ajuste suave de mãos e cauda segmentada |
| Caminhada e corrida | Pose terrestre de caminhada com articulação limitada | Passadas distintas, joelhos em flexão na fase de balanço, pés compensados, transferência de peso e braços em oposição às pernas |
| Levitação | Poses com pouca articulação entre os estados | Sustentação, deslocamento normal e deslocamento rápido com silhuetas distintas e movimento contínuo de mãos e cauda |
| Sono | Pose de repouso derivada do arquivo de origem | Levitação com oscilações pequenas de respiração e cauda |
| Ataque | Movimento genérico de braços | Concentração e extensão coordenada de tronco, mãos e dedos, com recuperação própria e base de ataque terrestre para contato com o chão |

A seleção visual usa a velocidade e o contato com o chão, com limiares distintos para entrada e saída da movimentação aérea. O controlador de movimento mistura as poses sem iniciar um segundo controlador. A levitação continua sendo o modo natural do Mewtwo. Caminhada e corrida são poses de contato exibidas com apoio induzido no cenário controlado.

A animação de ataque começa pelo evento de disparo já existente. O pico do gesto acompanha a saída e o início da trajetória do projétil. O instante de acerto continua variando conforme a distância e a colisão do projétil. As trilhas de preparação, extensão e recuperação não acrescentam partículas nem alteram a cadência de combate.

No Zapdos, as faces opostas das penas sem espessura competiam pelo mesmo plano de profundidade. O jogo recebe uma cópia do modelo com separação total de 1/32 de pixel nesses planos. As texturas, UVs de origem, pivôs e geometria fonte são preservados. As medidas de navegação e colisão continuam vindo do modelo aprovado.

## Validação

O cenário de animação registra quadros do cliente real, a trilha selecionada, a variação das juntas, disparos e a presença dos três Pokémon no mesmo enquadramento. Os cenários de solo usam contato controlado e os de voo exercitam movimentos normais, rápidos e mudanças de direção. O perfil de distribuição `legendary` exige carregamento e testes unitários, testes obrigatórios de servidor e a regressão visual das espécies afetadas e dos rigs vizinhos. Ele publica exatamente o JAR produzido no carregamento do cliente.
