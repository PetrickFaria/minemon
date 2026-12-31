# Minemon 2.22

Minemon 2.22 para Minecraft Java 1.21.11, NeoForge 21.11.48, Java 21 e GeckoLib 5.4.7. A branch é `port/minemon-1.21.11-neoforge`. A base da expansão foi o commit `cb68f57fffa820914c8a6c944a28ebe8676799f8`, com 222 espécies. A retomada partiu de `00cc6dd37d2218ee5f8225af11c833c78ecf7d0e`, com 413.

## Catálogo jogável

| Região | Registradas na base | Adicionadas | Registradas agora | Meta |
| --- | ---: | ---: | ---: | ---: |
| Kanto | 151 | 0 | 151 | 151 |
| Johto | 71 | 4 | 75 | 75 |
| Hoenn | 0 | 83 | 83 | 83 |
| Sinnoh | 0 | 56 | 56 | 56 |
| Unova | 0 | 56 | 56 | 56 |
| Kalos | 0 | 7 | 7 | 7 |
| Paldea | 0 | 5 | 5 | 5 |
| **Total** | **222** | **211** | **433** | **433** |

As 211 adições usam modelos, texturas e animações autorizados, com ajustes para GeckoLib e os perfis terrestre, aéreo, aquático e de levitação do Minemon. A auditoria por região identifica os arquivos de origem, os hashes e os clipes autorizados, adaptados ou gerados a partir dos movimentos e juntas do modelo. Golurk, Armarouge e Ceruledge usam sequências de texturas fornecidas pelos artistas. Spiritomb tem o modelo e a textura-base. Sua variante shiny original depende de camadas emissivas translúcidas que ainda exigem um adaptador de renderização. [Auditoria dos recursos](expansao-2.22) · [Licenças e atribuição](../../ASSET_LICENSES.md)

Deerling preserva a textura-base da primavera e as texturas de verão, outono e inverno, incluindo shiny. Os encontros selvagens do Minemon selecionam a aparência entre as quatro opções e salvam a escolha no indivíduo e na Pokébola. As variantes contam como a mesma espécie. As formas com rig, tipos ou regras diferentes, incluindo as outras formas de Deoxys, os mantos de Wormadam, as outras formas de Sawsbuck, os aparelhos de Rotom, Giratina Origem, as reversões primais e as fusões de Kyurem, ficam pendentes. As formas-base jogáveis usam os atributos e o comportamento registrados para elas.

### As 20 espécies integradas na retomada

- **Johto** — #243 Raikou, #244 Entei, #245 Suicune e #251 Celebi.
- **Hoenn** — #351 Castform.
- **Sinnoh** — #480 Uxie, #481 Mesprit, #482 Azelf, #485 Heatran, #488 Cresselia, #489 Phione, #490 Manaphy, #492 Shaymin e #493 Arceus.
- **Unova** — #638 Cobalion, #639 Terrakion e #640 Virizion.
- **Kalos** — #718 Zygarde.
- **Paldea** — #1007 Koraidon e #1008 Miraidon.

Cresselia e Virizion usam o material original do CavsCobbleMons 1.4 sob CC BY-NC 4.0. Para as outras 18 espécies, o projeto PokecubeMobs publica os modelos, as texturas e o XML de animação sob MIT. O Minemon preserva os vértices, a hierarquia dos ossos e o mapeamento das texturas dos modelos X3D. O importador adapta as trilhas numéricas e usa o controlador do Minemon para estados ausentes no XML original. Shaymin aparece na Forma Terrestre e Zygarde na Forma 50%. Arceus usa a paleta da forma Normal também nas superfícies de brilho cuja máscara separada está ausente da edição consultada. [CavsCobbleMons](https://modrinth.com/datapack/cavscobblemons/version/j9azip42) · [Licença do PokecubeMobs](https://github.com/Pokecube-Development/PokecubeMobs/blob/a656c3bda3025495ae96e3dce06b349026492df4/LICENSE)

## PokéC

Em **Capturados**, a aba **Todos** é a seleção inicial. Kanto, Johto, Hoenn, Sinnoh, Unova, Kalos e Paldea filtram os indivíduos pela estreia da espécie na Pokédex Nacional. A lista usa o UUID, inclui indivíduos da mesma espécie e mostra nome, vida, nível, XP, dano e estado de cada captura. O servidor envia os registros do treinador que abriu o terminal e atualiza os contadores após alterações na coleção.

A seleção regional opera sobre a lista recebida. A capacidade continua sendo determinada pelo nível de treinador, com um Pokémon ativo por vez. As ações do indivíduo ativo ficam no painel da captura. O terminal mantém seus slots de aquisição, conversão e transferência.

## JAR definitivo

O GitHub Actions publicou `minemon-2.22-1.21.11-neoforge.jar` com 433 espécies a partir do commit `0ecd84c4def3e067ec318c2a8ab9a791b06328f4`. O arquivo servido pelo link direto foi conferido byte a byte com o JAR da distribuição. [JAR direto](https://raw.githubusercontent.com/PetrickFaria/minemon/ae160bcb5ae0efeff0ae83405f1b14ee29361315/minemon-2.22-1.21.11-neoforge.jar) · [ZIP do GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53056080744/artifacts/18367154304)

O SHA-256 do JAR definitivo é `7bc39e1574210b169e260ed993a8c3aca680920c476a39d91d7180c1e26102c7`.

## Downloads de desenvolvimento

- Hoenn, 300 espécies. [GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53042797540) · [JAR direto](https://raw.githubusercontent.com/PetrickFaria/minemon/97333537308ce1833409b1e0f792f94ce40b0326/minemon-2.22-1.21.11-neoforge-dev.jar)
- Primeira integração das sete regiões, 411 espécies, commit `49248f3c56446f9a03ef933f8a61e138bc24b020`. [GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53044514912) · [JAR direto](https://raw.githubusercontent.com/PetrickFaria/minemon/0dbf87f7dcca116e54ffb371c278b51eac70f264/minemon-2.22-1.21.11-neoforge-dev.jar)

- Build anterior, 413 espécies, commit `40e48c8dd3c4da101aafe3b085d670be7af0e323`. [GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53046572828) · [ZIP do Actions](https://github.com/PetrickFaria/minemon/actions/runs/53046572828/artifacts/18363556597) · [JAR direto](https://raw.githubusercontent.com/PetrickFaria/minemon/b517f13a746370c1938de7697cfb50dee8cf10dc/minemon-2.22-1.21.11-neoforge-dev.jar)

O SHA-256 do JAR DEV de 413 espécies é `b32ae39ff3c9ad3eb5d1b6e5508f44eee297cee13dce9165a1fb14742bf7ca36`.

O workflow só publica o JAR definitivo quando os 433 números nacionais previstos estão no registro e todas as tarefas obrigatórias passam. Os links de desenvolvimento acima servem o binário `minemon-2.22-1.21.11-neoforge-dev.jar`.

## Validação anterior com 413 espécies

- A compilação atual passou nos testes unitários e na inicialização do cliente. O GeckoLib carregou 413 espécies e 5.689 clipes. Os sinais duplicados e os nomes de função Molang capitalizados da animação original de Deoxys foram normalizados antes do carregamento. [Verificação do build publicado](https://github.com/PetrickFaria/minemon/actions/runs/53046572828)
- Os testes de renderização e movimento no mundo cobriram as 413 espécies. Dezoito lotes passaram no GitHub Actions e o lote de 22 espécies interrompido pelo clipe de Deoxys passou inteiro na repetição local com o código do JAR publicado. Deoxys e Genesect passaram também em um teste dedicado do mesmo build. [Matriz de renderização](https://github.com/PetrickFaria/minemon/actions/runs/53045920905)
- O servidor dedicado passou nos 179 GameTests do catálogo de 413 espécies. A comparação com o Minemon 2.21 verificou as 222 espécies da base e mediu as 191 adições. Os testes observaram movimento, colisão, sono, despertar, retaliação e encerramento do combate. O cenário de captura recolheu e soltou um exemplar de cada espécie, verificou a identidade, a progressão e a rejeição da Pokébola de outro treinador. [Servidor no GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53045920905/job/164256549849)
- No cliente, o primeiro cenário verificou abas vazias, contadores, rolagem, troca de escala, atualizações durante a captura, duplicatas e a aparência de inverno de Deerling. Um segundo cenário persistiu 413 Pokébolas em barris, encerrou e reabriu o Minecraft e conferiu os mesmos UUIDs e a região de cada indivíduo. [Abas do PokéC](https://github.com/PetrickFaria/minemon/actions/runs/53045920905/job/164256550243) · [Catálogo e reabertura](https://github.com/PetrickFaria/minemon/actions/runs/53045920905/job/164256550369)
- Em um servidor dedicado local e no GitHub Actions, dois clientes abriram o PokéC após o login. O primeiro viu seu Treecko em Hoenn, com Paldea vazia. O segundo viu seu Cyclizar em Paldea, com Hoenn vazia. A verificação pode ser repetida com `python3 tools/test_regional_multiplayer.py`. [Multiplayer no GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53045920905/job/164256550436)

## Validação com 433 espécies

- O cliente carregou **433 modelos e 5.873 clipes**. O teste dentro do mundo verificou texturas e movimento das 20 novas espécies, com articulação ativa e ovos únicos na ordem da Pokédex Nacional.
- O teste de catálogo do servidor registrou movimento, sono, despertar, retaliação e encerramento de combate das 433 espécies. A comparação com o DEV anterior cobriu 413 espécies existentes e 20 novas. O teste de Pokébola verificou recolhimento, liberação, identidade, progressão e acesso exclusivo do proprietário para todas as 433.
- O teste de áudio em recuperação agora aguarda a atualização da luz do mundo e roda em um cenário separado do teste que alterna dia e noite. A regra de áudio do jogo permanece a mesma.
- Um cenário preencheu 433 Pokébolas no mundo. Depois de salvar, encerrar o processo e reabrir o Minecraft, o cliente confirmou os mesmos UUIDs e a mesma região para cada indivíduo.
- Os 179 GameTests passaram na repetição local e no GitHub Actions. Suicune, Phione e Manaphy também foram verificados no meio aquático. Arceus e Koraidon passaram pelo teste de voo. [Servidor no GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53056080744/job/164290459966)
- Em um servidor dedicado do GitHub Actions, dois clientes conectados viram somente as próprias capturas. [Teste multiplayer](https://github.com/PetrickFaria/minemon/actions/runs/53056080744/job/164290459954) · [Reabertura com as 433 espécies](https://github.com/PetrickFaria/minemon/actions/runs/53056080744/job/164290459982)
- O GitHub Actions aprovou os 20 lotes de renderização e completou a distribuição. A compilação local aprovou os 176 testes unitários. [Execução da distribuição](https://github.com/PetrickFaria/minemon/actions/runs/53056080744)
