# Minemon 2.21 para NeoForge

Este pacote de desenvolvimento expande o catálogo de 151 para 222 espécies jogáveis. O executável usa `minemon_gen1`, Minecraft Java 1.21.11, NeoForge 21.11.48, Java 21 e GeckoLib 5.4.7.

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

Raikou (#243), Entei (#244), Suicune (#245) e Celebi (#251) têm dados no Cobblemon 1.8.4, mas a edição auditada não contém os recursos visuais dessas espécies. A planilha do Mega Showdown exige autorização escrita para os três modelos de Kizuato. MysticMons inclui um Celebi, mas seus créditos coletivos não permitem confirmar os direitos de adaptação e redistribuição desse recurso específico. Os quatro números permanecem fora do catálogo jogável. [Créditos do Mega Showdown](https://docs.google.com/spreadsheets/d/1VPRia2W_7wqhbwSGv1845qmXw_FtjZ4FDhr58fRZFSM/edit) · [MysticMons](https://modrinth.com/datapack/mysticmons)

## Validação comparativa

O mundo de referência da versão 2.20 cobriu as 151 espécies no servidor dedicado e no cliente. O primeiro lote 2.21 cobriu 222 espécies em NeoForge e registrou locomoção, colisão, sono, despertar, retaliação, dano e término do combate. [Servidor 2.20](https://github.com/PetrickFaria/minemon/actions/runs/53031120254) · [Cliente 2.20](https://github.com/PetrickFaria/minemon/actions/runs/53035278578) · [Servidor do primeiro lote 2.21](https://github.com/PetrickFaria/minemon/actions/runs/53037089537)

O JAR intermediário saiu do GitHub Actions e pode ser baixado diretamente. [Execução do Actions](https://github.com/PetrickFaria/minemon/actions/runs/53037047605) · [Minemon 2.21 DEV](https://raw.githubusercontent.com/PetrickFaria/minemon/10804e3474fce0a121e046a32c64b79283c318a0/minemon-2.21-1.21.11-neoforge-dev.jar)
