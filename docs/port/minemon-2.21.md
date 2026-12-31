# Minemon 2.21 para NeoForge

A versão 2.21 expande o catálogo de 151 para 222 espécies jogáveis. O executável usa `minemon_gen1`, Minecraft Java 1.21.11, NeoForge 21.11.48, Java 21 e GeckoLib 5.4.7.

## Modelos e animações

A comparação com o Cobblemon 1.8.4 encontrou 146 modelos idênticos e cinco diferenças em Kanto. Foram preservados os 151 modelos, as 151 texturas e os clipes personalizados aprovados. As diferenças de malha avaliadas envolvem a face e os localizadores da linha de Bulbasaur, a hierarquia da cabeça de Fearow e as articulações das asas de Golbat. A textura de Arbok tem uma diferença localizada no desenho do capuz.

Kanto recebeu 267 associações adicionais, incluindo 44 para ataque, 101 para impacto, 63 para corrida, 27 para natação rápida e 32 para estados de voo. Os novos clipes complementam os já associados e preservam os ciclos especiais. A auditoria registra as associações e os recursos por espécie. [Auditoria individual](cobblemon-1.8.4-audit.json)

Johto usa as malhas, as texturas normais e as 71 texturas shiny da publicação de referência. As animações aproveitam as articulações dos modelos importados. As 71 entidades reutilizam registro, IA, navegação, combate, experiência, treinador, ovos, PokéC e persistência. O sorteio natural de shiny usa 1 em 4.096 quando a espécie tem textura própria.

## Espécies adicionadas

- #152 Chikorita, #153 Bayleef, #154 Meganium, #155 Cyndaquil, #156 Quilava, #157 Typhlosion, #158 Totodile, #159 Croconaw, #160 Feraligatr, #161 Sentret.
- #162 Furret, #163 Hoothoot, #164 Noctowl, #165 Ledyba, #166 Ledian, #167 Spinarak, #168 Ariados, #169 Crobat, #170 Chinchou, #171 Lanturn.
- #175 Togepi, #179 Mareep, #183 Marill, #184 Azumarill, #190 Aipom, #191 Sunkern, #192 Sunflora, #193 Yanma, #194 Wooper, #195 Quagsire.
- #196 Espeon, #197 Umbreon, #198 Murkrow, #199 Slowking, #200 Misdreavus, #202 Wobbuffet, #204 Pineco, #207 Gligar, #208 Steelix, #209 Snubbull.
- #212 Scizor, #214 Heracross, #215 Sneasel, #216 Teddiursa, #217 Ursaring, #218 Slugma, #219 Magcargo, #220 Swinub, #221 Piloswine, #222 Corsola.
- #223 Remoraid, #225 Delibird, #226 Mantine, #227 Skarmory, #228 Houndour, #229 Houndoom, #230 Kingdra, #231 Phanpy, #232 Donphan, #236 Tyrogue.
- #237 Hitmontop, #238 Smoochum, #239 Elekid, #240 Magby, #241 Miltank, #242 Blissey, #246 Larvitar, #247 Pupitar, #248 Tyranitar, #249 Lugia.
- #250 Ho-Oh.

## Recursos pendentes

Raikou (#243), Entei (#244), Suicune (#245) e Celebi (#251) aparecem na edição Cobblemon 1.8.4 apenas como dados de espécie. A planilha do Mega Showdown exige autorização escrita para os três modelos de Kizuato. MysticMons inclui um Celebi, mas seus créditos coletivos não permitem confirmar os direitos de adaptação e redistribuição desse recurso específico. Os quatro números permanecem fora do catálogo jogável. [Créditos do Mega Showdown](https://docs.google.com/spreadsheets/d/1VPRia2W_7wqhbwSGv1845qmXw_FtjZ4FDhr58fRZFSM/edit) · [MysticMons](https://modrinth.com/datapack/mysticmons)

## Validação comparativa

O mundo de referência da versão 2.20 cobriu as 151 espécies no servidor dedicado e no cliente. O primeiro lote 2.21 cobriu 222 espécies em NeoForge e registrou locomoção, colisão, sono, despertar, retaliação, dano e término do combate. [Servidor 2.20](https://github.com/PetrickFaria/minemon/actions/runs/53031120254) · [Cliente 2.20](https://github.com/PetrickFaria/minemon/actions/runs/53035278578) · [Servidor do primeiro lote 2.21](https://github.com/PetrickFaria/minemon/actions/runs/53037089537)

A rodada com a revisão de Kanto registrou a inicialização de 222 espécies e 3.638 clipes. O servidor dedicado aprovou 179 GameTests. A comparação do servidor mediu locomoção, colisão, repouso, despertar, dano e seleção de alvo para todas as espécies. A amostra coletiva inclui 17 medições de tempo e memória com 222 entidades presentes. [Comparação Kanto](evidence/minemon-2.21/comparison.csv) · [Resultados Johto](evidence/minemon-2.21/added.csv) · [Medições de carga](evidence/minemon-2.21/neoforge-load.csv)

O recolhimento e a liberação das 222 espécies preservaram o UUID, o nível, o proprietário e a marca shiny. O teste rejeitou a liberação pelo outro treinador. As 35 evoluções que envolvem Johto preservaram progresso, nome e proprietário e mantiveram um Pokémon ativo. Os testes existentes preservaram o limite de captura por nível, a reprodução com um Pokémon ativo e os testes da Master Ball. [Recolhimento e liberação](evidence/minemon-2.21/capture-release.csv) · [Evoluções](evidence/minemon-2.21/johto-evolution.csv)

A reabertura em outro processo preservou o sono no fundo do Gyarados selvagem, sentado e em modo Livre. Uma cópia de um mundo salvo na versão 2.19 também foi reaberta em 2.21 e preservou os três estados. [Cópia de mundo 2.19 reaberta em 2.21](evidence/minemon-2.21/reopen-2.19.txt) Os cenários de voo e natação confirmaram repouso, deslocamento normal e rápido nas espécies flexíveis selecionadas. Um servidor de teste em loopback aceitou dois clientes Minecraft simultaneamente e registrou uma Chikorita shiny na sessão. [Execução de validação](https://github.com/PetrickFaria/minemon/actions/runs/53039805546) · [Teste multiplayer](evidence/minemon-2.21/multiplayer.txt)

A primeira rodada ampliada do cliente encontrou duas regressões. Gengar agora seleciona a corrida terrestre a partir do seu passo nativo. Mew voltou a usar sua própria pose de avanço aéreo, com as chaves de braço e cauda da fonte. Os dois passaram no reteste direcionado com ataque, impacto e sono. [Rodada que identificou as regressões](https://github.com/PetrickFaria/minemon/actions/runs/53038272494) · [Reteste](evidence/minemon-2.21/kanto-regression.txt)

A rodada final verificou ataque, reação a dano e sono renderizados em cada uma das 222 espécies. O PokéC preservou o brilho seletivo em sete condições de iluminação e orientação, além de registrar as prévias do catálogo ampliado. [Comparação 2.20 e 2.21 no cliente](evidence/minemon-2.21/client-comparison.csv) · [Estados renderizados](evidence/minemon-2.21/client-states.csv) · [Brilho seletivo do PokéC](evidence/minemon-2.21/pokec-glow.txt)

## Download

O JAR de distribuição foi compilado de `8ef4561d4bb02fc8fd362f06e275947683b91fe5` na branch `port/minemon-1.21.11-neoforge`. A cópia direta usa o tipo `application/octet-stream` e corresponde byte a byte ao JAR do Actions. [Baixar minemon-2.21-1.21.11-neoforge.jar](https://raw.githubusercontent.com/PetrickFaria/minemon/87f50b0c708582abbe4d30ee266ec85ef52a6de5/minemon-2.21-1.21.11-neoforge.jar) · [Artefato no Actions](https://github.com/PetrickFaria/minemon/actions/runs/53039805546/artifacts/18361835835) · [SHA-256](evidence/minemon-2.21/SHA256SUMS)

O JAR intermediário saiu do GitHub Actions e pode ser baixado diretamente. [Execução do Actions](https://github.com/PetrickFaria/minemon/actions/runs/53037047605) · [Minemon 2.21 DEV](https://raw.githubusercontent.com/PetrickFaria/minemon/10804e3474fce0a121e046a32c64b79283c318a0/minemon-2.21-1.21.11-neoforge-dev.jar)
