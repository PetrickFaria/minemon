# Minemon 2.22

Build de desenvolvimento para Minecraft Java 1.21.11, NeoForge 21.11.48, Java 21 e GeckoLib 5.4.7. A branch é `port/minemon-1.21.11-neoforge`. A base do trabalho foi o commit `cb68f57fffa820914c8a6c944a28ebe8676799f8`, com 222 espécies registradas.

## Catálogo jogável

| Região | Registradas na base | Adicionadas | Registradas agora | Meta |
| --- | ---: | ---: | ---: | ---: |
| Kanto | 151 | 0 | 151 | 151 |
| Johto | 71 | 0 | 71 | 75 |
| Hoenn | 0 | 82 | 82 | 83 |
| Sinnoh | 0 | 47 | 47 | 56 |
| Unova | 0 | 53 | 53 | 56 |
| Kalos | 0 | 6 | 6 | 7 |
| Paldea | 0 | 3 | 3 | 5 |
| **Total** | **222** | **191** | **413** | **433** |

As 191 adições usam modelos, texturas e animações autorizados, com ajustes para GeckoLib e os perfis terrestre, aéreo, aquático e de levitação do Minemon. A auditoria por região identifica os arquivos de origem, os hashes e os clipes autorizados, adaptados ou gerados a partir dos movimentos e juntas do modelo. Golurk, Armarouge e Ceruledge usam sequências de texturas fornecidas pelos artistas. Spiritomb tem o modelo e a textura-base. Sua variante shiny original depende de camadas emissivas translúcidas que ainda exigem um adaptador de renderização. [Auditoria dos recursos](expansao-2.22) · [Licenças e atribuição](../../ASSET_LICENSES.md)

Deerling preserva a textura-base da primavera e as texturas de verão, outono e inverno, incluindo shiny. Os encontros selvagens do Minemon selecionam a aparência entre as quatro opções e salvam a escolha no indivíduo e na Pokébola. As variantes contam como a mesma espécie. As formas com rig, tipos ou regras diferentes, incluindo as outras formas de Deoxys, os mantos de Wormadam, as outras formas de Sawsbuck, os aparelhos de Rotom, Giratina Origem, as reversões primais e as fusões de Kyurem, ficam pendentes. As formas-base jogáveis usam os atributos e o comportamento registrados para elas.

### Espécies aguardando recursos autorizados

- **Johto:** #243 Raikou, #244 Entei, #245 Suicune e #251 Celebi.
- **Hoenn:** #351 Castform.
- **Sinnoh:** #480 Uxie, #481 Mesprit, #482 Azelf, #485 Heatran, #488 Cresselia, #489 Phione, #490 Manaphy, #492 Shaymin e #493 Arceus.
- **Unova:** #638 Cobalion, #639 Terrakion e #640 Virizion.
- **Kalos:** #718 Zygarde.
- **Paldea:** #1007 Koraidon e #1008 Miraidon.

A auditoria verificou os arquivos do Cobblemon 1.8.4, o repositório de arte e pacotes alternativos com licenças publicadas. Ainda falta um conjunto com modelo, textura, animações e permissão de redistribuição confirmada para essas 20 espécies. Os números nacionais foram preservados.

## PokéC

Em **Capturados**, a aba **Todos** é a seleção inicial. Kanto, Johto, Hoenn, Sinnoh, Unova, Kalos e Paldea filtram os indivíduos pela estreia da espécie na Pokédex Nacional. A lista usa o UUID, inclui indivíduos da mesma espécie e mostra nome, vida, nível, XP, dano e estado de cada captura. O servidor envia os registros do treinador que abriu o terminal e atualiza os contadores após alterações na coleção.

A seleção regional opera sobre a lista recebida. A capacidade continua sendo determinada pelo nível de treinador, com um Pokémon ativo por vez. As ações do indivíduo ativo ficam no painel da captura. O terminal mantém seus slots de aquisição, conversão e transferência.

## Downloads de desenvolvimento

- Hoenn, 300 espécies. [GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53042797540) · [JAR direto](https://raw.githubusercontent.com/PetrickFaria/minemon/97333537308ce1833409b1e0f792f94ce40b0326/minemon-2.22-1.21.11-neoforge-dev.jar)
- Primeira integração das sete regiões, 411 espécies, commit `49248f3c56446f9a03ef933f8a61e138bc24b020`. [GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53044514912) · [JAR direto](https://raw.githubusercontent.com/PetrickFaria/minemon/0dbf87f7dcca116e54ffb371c278b51eac70f264/minemon-2.22-1.21.11-neoforge-dev.jar)

O workflow só publica o JAR definitivo quando os 433 números nacionais previstos estão no registro e todas as tarefas obrigatórias passam. Os links de desenvolvimento acima servem o binário `minemon-2.22-1.21.11-neoforge-dev.jar`.
