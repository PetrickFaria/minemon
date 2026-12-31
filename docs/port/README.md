# Minemon 2.18 no NeoForge

## A. Desenvolvimento

A branch `port/minemon-1.21.11-neoforge` parte de [14a743cf](https://github.com/PetrickFaria/minemon/commit/14a743cf315c0fb69e5be4cd24fccb4913a1dcf2), ponta de `fix/minemon-2.15-six-ingame-corrections` na revisão. Conferi as referências, o [PR 2](https://github.com/PetrickFaria/minemon/pull/2) e a [execução do Forge](https://github.com/PetrickFaria/minemon/actions/runs/43940164727). Essa linha já continha a versão 2.18 e as 151 entidades. A main antiga tinha seis. As branches originais permaneceram intactas.

| Commit | Alteração |
|---|---|
| aa086f57 | Primeiro porte executável, registros, cliente, servidor e empacotamento |
| 3a42253a | Suítes de validação, chegada ao fundo e rotas de retorno |
| ac4e6ac4 | Custo das buscas, migração, captura e poses do GeckoLib 5 |
| a8c3a124 | Isolamento dos mundos e instrumentação de renderização |
| b693d169 | Enquadramento do PokéC, aura do Gastly e reabertura |
| 4fc43b358ca396a480d13afd144c538d4475de6a | Aproximação em combate, carga e verificação do binário |
| 8e25f997d85203e5bab69883283f8cce6bf74624 | Mira de projéteis em alvos abaixo do atacante |
| ffeb6a6652f634629ef544d603e1867f8088d96e | Saída de bordas para dormir e novo teste de regressão do Snorlax |
| fabc5f9444f9b1907c90afb3a9c09e68b1951733 | Intervalos de patrulha aérea, pouso na borda e disparos laterais |
| 717bbd4ab2b8eb7368eb443ec6d3bf565dc0ad83 | Carregamento completo das piscinas no teste com quatro orientações |

Minecraft 1.19.2, Forge 43.5.0 e Java 17 continuam como referência. O destino usa Minecraft 1.21.11, NeoForge 21.11.48, Java 21, GeckoLib 5.4.7, Gradle 8.14.3 e ModDevGradle 2.0.152. JLayer 1.0.1 vem incorporado.

O porte conserva o identificador `minemon_gen1`, os recursos artísticos e os objetivos personalizados de IA. Inclui registros de espécies, blocos e itens, navegação e colisão, combate, eventos, comandos, configurações, dados persistentes, componentes de itens, receitas, pacotes CustomPacketPayload e codecs, telas, modelos e estados de renderização do GeckoLib 5. A preparação de recursos adapta os formatos de modelos, transparência, cores e partículas. Os cenários de diagnóstico ficam fora do JAR.

## B. Comparação dos mundos

Executei clientes Minecraft com saves independentes A (Forge) e B (NeoForge), além de servidores GameTest nas duas versões. Os clientes usaram mundos planos de semente 30220261024, piso em Y 100 e arenas construídas. Os servidores usam coordenadas relativas ao molde, pois a origem absoluta varia. Os cenários controlam posição inicial, obstáculos, água e relógio. A equivalência vem da geometria e das condições de cada teste.

* [Catálogo inicial](evidence/initial/comparison.csv) e [após as correções](evidence/optimized/comparison.csv). Há 151 espécies registradas entre as 1.025 entradas da Pokédex. Cada servidor registrou [4.228 amostras A](evidence/optimized/forge-paths.csv) e [4.228 amostras B](evidence/optimized/neoforge-paths.csv) em células de 16 × 16, com obstáculos e água de 14 blocos nas células aquáticas. Os valores Y são relativos à arena.
* O comparador verifica deslocamento diurno, bloqueios, pelo menos 60 ticks de sono, 60 acordado, reação a dano, aquisição de alvo, dano real ao oponente, saída de combate e sobrevivência. Os bits 1, 2 e 4 registram dano recebido, alvo e ataque. Há horários próprios para espécies noturnas. Distâncias, alturas e picos de passo permitem revisar trajetórias sem exigir igualdade numérica.
* A apresentou alertas em 15 espécies. B inicialmente teve 14. Treze visitantes aquáticos em solo seco e Fearow não se deslocaram na janela. Corrigi a escolha de percursos curtos em terra e no ar, o tempo ocioso e a recuperação de rotas. O outro alerta em A foi o sono do Gyarados. B passou nos critérios do catálogo para 151/151.
* [Comparação dos clientes](evidence/clients.csv) com IDs dos artefatos por espécie. Os quatro grupos de [A](https://github.com/PetrickFaria/minemon/actions/runs/53009561867) e os grupos de B [1–25](https://github.com/PetrickFaria/minemon/actions/runs/53009178481) e [26–151](https://github.com/PetrickFaria/minemon/actions/runs/53007885008) concluíram renderização, caminhada, repouso, corrida e repouso final. São fases de movimento controlado, com os clipes disponíveis para cada modelo. A medição da asa de Fearow passou a considerar a rotação de base de 90° no GeckoLib 5. Esses grupos passaram em revisões intermediárias. Outras tarefas falharam nessas execuções de B.
* [Articulações e clipes por espécie](evidence/articulation.csv). Os nomes dos clipes nas fases estáveis e a cobertura coincidiram em A e B. **139 perfis aprovados** nas duas versões, 43 com corrida própria e 96 sem clipe de corrida próprio. **12 sem aprovação de marcha** nas duas versões por usarem alternativas do original ou pose estática (Cubone, Haunter, Jynx, Kakuna, Magmar, Marowak, Metapod, Muk, Seel, Tangela, Tentacool, Tentacruel). Para reproduzir, extraia os grupos aprovados em duas pastas e execute `python3 docs/port/compare_articulation.py pasta-A pasta-B > poses.csv`.
* [Inicialização](evidence/neoforge-startup.txt) com 2.267 clipes. Também verifiquei [PokéC](evidence/client-validation-treats.txt) com as 151 prévias e repetições, [brilho seletivo](evidence/client-validation-pokec-glow.txt) em sete condições, [linha fantasma](evidence/client-validation-ghost-line.txt), [gerenciamento](evidence/client-validation-pokemon-management.txt) e [sono](evidence/client-validation-night.txt). Há imagens de referência na [pasta de evidências](evidence).

## C. Gyarados

O [cliente A](evidence/forge-client.txt) mostrou o sono correto na primeira noite. Na segunda, em modo Livre, a navegação já tinha terminado perto do alvo (14, 102, 8), mas o corpo estava em (15,566 / 101,969 / 9,820), em repouso e ainda acordado. O deslocamento entre o último nó válido para o corpo largo e o centro nominal impedia reconhecer a chegada. Na [prova de profundidade A](evidence/forge-depths.txt), passou em 14 e 20 blocos. Em 8 permaneceu a 5,556 blocos do piso até o tick 961. Os registros indicaram falha de chegada no servidor. Quando o sono realmente começava, o cliente fechava os olhos.

B reconhece o nó alcançado para o destino correspondente com acesso livre. Na correção final em pouca água, aplica movimento físico de até 0,08 bloco por passo, verificando o volume percorrido, água, blocos e entidades. A descida não usa teletransporte.

[Em B](evidence/neoforge-depths.txt), as 15 etapas passaram em 8, 14 e 20 blocos, cada uma com dia, duas noites e dois amanheceres. A base do corpo estabilizou a 0,015 bloco do fundo durante o sono. A altura diurna voltou para perto de 5,57, 11,57 e 17,57 blocos respectivamente. O [cliente B](evidence/neoforge-client.txt) também verificou a piscina de 18 blocos, postura, pálpebras fechadas, despertar e retorno ao nado nas condições aplicáveis a selvagem, Livre e sentado.

| [Forge](evidence/forge-deep.png) | [NeoForge](evidence/neoforge-deep.png) |
|---|---|
| ![Fundo em A](evidence/forge-deep.png) | ![Fundo em B](evidence/neoforge-deep.png) |

[Água rasa em A](evidence/forge-shallow.png) · [Sono em B](evidence/night-gyarados.png) · [Grupo no fundo em B](evidence/followup-gyarados-bottom-sleep.png)

## D. Testes e limites

Os 176 testes unitários do Forge passaram. O primeiro porte exigiu adaptar a suíte antiga. O relatório de unidade da distribuição NeoForge registra 176 testes, zero falhas e zero ignorados.

Os primeiros ensaios tiveram interrupções por tempo e problemas de preparação dos mundos. A [execução de comparação](https://github.com/PetrickFaria/minemon/actions/runs/53009178481) falhou em Goldeen e Spearow. Corrigi a cobertura de chunks na borda e o horário herdado no cenário de voo. A [verificação posterior](https://github.com/PetrickFaria/minemon/actions/runs/53010717699) passou em sono, pose de Alakazam e reabertura, mas falhou em um dos 169 testes do servidor. Bulbasaur podia ficar fora de alcance ao tentar uma aproximação diagonal entre outras entidades. A IA agora considera o caminho direto até o alcance desejado quando livre. Repeti os casos afetados antes da suíte completa. Também agrupei buscas de rota e introduzi uma espera após buscas frustradas para reduzir o custo em combate.

Na [primeira distribuição](https://github.com/PetrickFaria/minemon/actions/runs/53011472206), 168/169 passaram. Pidgey recuou sem causar dano ao zumbi. A mira anterior escolhia a borda superior mais próxima, onde um tiro descendente pode tangenciar a caixa de colisão. O novo cálculo prioriza o centro quando visível e dentro do alcance. Mantém as alternativas de borda e cobertura parcial. Os nove testes da execução dirigida passaram antes da repetição completa.

A [segunda distribuição](https://github.com/PetrickFaria/minemon/actions/runs/53012217162) passou em Pidgey, mas falhou no catálogo (168/169). [Snorlax](evidence/snorlax-ledge.txt) parou com parte do corpo sobre um degrau, sem apoio sob o centro. A navegação indicava chegada e o contador de sono ficou zerado. Agora uma criatura larga nessa situação procura um piso adjacente um bloco abaixo, verifica a passagem da caixa de colisão e caminha para fora da borda. O novo teste wideledgesleep usa a posição relativa registrada e exige sono no piso, sem interseção. Passou na execução isolada. O [teste integrado de combate e reabertura](evidence/aim-followup.txt) também passou após a correção de mira.

A [repetição local de ffeb6a66](evidence/repeat/comparison.csv) passou nas 151 espécies. Na [terceira distribuição](https://github.com/PetrickFaria/minemon/actions/runs/53012762744), 169/170 passaram. O novo teste da borda passou, mas o catálogo registrou [Aerodactyl quase imóvel](evidence/aerodactyl-idle.txt) na primeira janela diurna. Nenhum passo passou de 0,01 bloco naquele intervalo. O voo reapareceu no próximo dia. A patrulha aérea agora mede a espera pelos ticks da entidade, descarta caminhos já encerrados e tenta novamente mais cedo se não houve progresso. O critério de movimento do catálogo permanece igual.

Na repetição local, [Aerodactyl voltou a voar, Doduo e Rhyhorn adquiriram o alvo sem causar dano](evidence/retaliation-ledge.txt). Uma rodada posterior registrou [Voltorb sem acertar o alvo e Aerodactyl sem dormir junto ao degrau](evidence/flight-and-combat.txt). Incluí o pouso de voadores grandes na saída de borda. Para combatentes no chão com disparo obstruído, a IA procura uma linha de tiro lateral respeitando a colisão do corpo, a distância do agressor e o alcance do ataque. Dois novos testes exigem dano após contornar uma coluna com uma parede atrás do atirador. O caso de Rhyhorn falhou até corrigir a posição inicial e a orientação do deslocamento lateral sem arredondar a posição ao centro do bloco. Os 16 testes dirigidos passaram. A coleta de falhas do catálogo agora inclui mira e elegibilidade de tiro. A falha isolada de Voltorb não teve causa confirmada.

Em fabc5f94 houve uma [falha de dano do Blastoise](evidence/blastoise.txt) apesar de recarga e linha de tiro no fim da janela. A [repetição local](evidence/fabc/local.csv) e o [catálogo do Actions](evidence/fabc/comparison.csv) passaram nos 151 casos. O motivo da falha intermitente permanece inconclusivo. A [quarta distribuição](https://github.com/PetrickFaria/minemon/actions/runs/53014192571) terminou com 171/172 no servidor. Um [Gyarados da terceira piscina](evidence/heading-2.txt) parou imediatamente ao cruzar a fronteira X = −4.232.864. As nove amostras mostraram a mesma posição, orientação e velocidade não nula. O cenário mantinha ativo só o chunk do centro de cada piscina. Agora mantém todos os chunks das quatro piscinas ativos e libera os que acrescentou. Os [15 testes dirigidos](evidence/pools.txt) passaram. Os quatro Gyarados chegaram ao fundo e dormiram em 211 ticks, com passo máximo de 0,098 bloco.

### Persistência e interação

* [Captura em sobrevivência](evidence/wild-capture-client-pass.txt), [primeira reabertura](evidence/wild-capture-reopen-1.txt) e [segunda reabertura](evidence/wild-capture-reopen-2.txt) confirmaram Pokébola ocupada, dono, XP e ausência de encontro duplicado. A primeira tentativa em criativo manteve a bola vazia e colocou o resultado em outro slot. A prova em sobrevivência cobre o consumo normal.
* [Cópia do save A aberta em B](evidence/forge-copy-on-neoforge.txt). A cópia passou de DataVersion 3120 para 4671, mantendo vínculo, modos, sono e XP de treinador observado (0,5). Com o jogo fechado, esvazie entradas e saídas pendentes do PokéC e guarde um backup. Com nbtlib 2.0.4, use `python3 tools/copy_forge_save.py /caminho/original /caminho/copia-nova`. O script exige destino inexistente e transfere as chaves do Minemon de ForgeData para NeoForgeData. Abra somente a cópia na versão nova. Outros mods, inventários e configurações diferentes dos testados continuam sem garantia de conversão.
* O servidor dedicado exercitou IA, interações, propriedade e múltiplos jogadores simulados. O cliente integrado exercitou sincronização e persistência em processos separados. Faltou uma sessão com duas contas remotas simultâneas. A cobertura por espécie não inclui todas as combinações de escada, colisão, comando, configuração, ataque e pose de sono. Alguns modelos reutilizam clipes aquáticos em repouso. Há avisos de instruções de animação, como wing_flap. A reprodução de cada som e o aspecto de cada quadro não foram confirmados individualmente.

### Desempenho

[Cliente NeoForge](evidence/client-load.txt) com Xvfb, Mesa llvmpipe, quatro CPUs, câmera fixa e [151 entidades](evidence/load.png). Cada janela teve 5 s de aquecimento e 15 s de coleta. Medição anterior ao último ajuste de aproximação em combate.

| Fase | FPS | p95 quadro (ms) | TPS | Tick médio (ms) | Heap (MiB) | CPU do processo (ms) |
|---|---:|---:|---:|---:|---:|---:|
| Vazio | 24,58 | 73,4 | 20,01 | 12,88 | 1145 | 27850 |
| 151 | 8,30 | 154,2 | 20,02 | 19,05 | 1202 | 31440 |
| 151 mantidos | 9,49 | 151,7 | 19,98 | 15,22 | 1082 | 26410 |
| Após retirada | 27,72 | 54,8 | 20,01 | 3,64 | 1208 | 23350 |

Houve queda de FPS com renderização por software. O servidor integrado manteve aproximadamente 20 TPS. A janela curta e o heap final acima do inicial deixam em aberto vazamentos e acúmulo de tarefas de longa duração. Os registros de carga [A](evidence/optimized/forge-load.csv) e [B](evidence/optimized/neoforge-load.csv) usam GameTest acelerado com diferentes cargas concorrentes. CPU é cumulativa nesses CSVs. Evite inferir ganho percentual entre versões.

### Reprodução

Em uma exportação limpa de 14a743cf, instale a instrumentação com `python3 tools/install_catalog_fixture.py /caminho/exportacao` a partir desta branch. Na exportação use Java 17, `python3 tools/prepare_gametest_world.py` e `bash gradlew runGameTestServer -PfollowupGameTest=bottom`. Em B use Java 21 e `./gradlew runGameTestServer -Pvalidation`. Guarde as saídas completas e execute `python3 tools/compare_catalog.py forge.log neo.log resultados`. Para o cliente, o [workflow](../../.github/workflows/build.yml) oferece reference para A, catalog para B e scenarios para casos dirigidos. Use `python3 tools/compare_clients.py logs-A/* -- logs-B/* > clients.csv` com os logs completos dos jobs de grupos aprovados, sem duplicar espécies. Os artefatos do Actions estão sujeitos ao prazo de retenção.

## E. Distribuição

O [primeiro DEV](https://github.com/PetrickFaria/minemon/actions/runs/53004885792/artifacts/18346466128) foi disponibilizado após a inicialização. O [DEV seguinte](https://github.com/PetrickFaria/minemon/actions/runs/53007885984/artifacts/18345844852) incluiu as correções da suíte. O fluxo de distribuição exige desenvolvimento e servidor concluídos com sucesso e reaproveita o binário gerado. As suítes opcionais de clientes têm execuções próprias.

### Resultado da distribuição 717bbd4a

A [execução 53015012033](https://github.com/PetrickFaria/minemon/actions/runs/53015012033) concluiu inicialização, 176 testes unitários sem falhas ou ignorados, [172 testes obrigatórios no servidor](evidence/distribution/server.txt) (171 do mod e um do Minecraft) e empacotamento. O [catálogo final](evidence/distribution/comparison.csv) passou nas 151 espécies, incluindo Voltorb e Blastoise. Estão disponíveis [trajetórias](evidence/distribution/neoforge-paths.csv) e [carga](evidence/distribution/neoforge-load.csv). O comparador reutilizou a mesma referência Forge.

Fora do fluxo de distribuição, [o cliente dessa revisão](evidence/distribution/client-validation-followup.txt) confirmou o sono, o combate de Pidgey, o amanhecer e a segunda noite. A [primeira reabertura](evidence/distribution/reopen.txt) acusou perda de sono do Gyarados. Na leitura dos arquivos de entidades do save após a falha, os três tinham MinemonSleeping = 1 e Y = 101,015. Duas cópias reabertas em processos independentes passaram, inclusive pálpebras fechadas e estabilidade dos estados no cliente e no servidor. A causa da leitura intermitente durante a reabertura permanece em aberto.

O [comparador de arquivos](compare_assets.py) conferiu [os JARs 2.18](evidence/assets.txt). As 151 geometrias, 213 texturas do namespace minemon_gen1 e 295 arquivos de licenças originais estão presentes e idênticos byte a byte. Os 151 arquivos de animação contêm 2.267 clipes. A comparação JSON aceita troca de ordem de chaves e as adaptações de sintaxe MoLang para GeckoLib 5 em 16 arquivos. Execute `python3 docs/port/compare_assets.py original.jar porte.jar`.

[Baixar o ZIP do GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53015012033/artifacts/18349933363). Extraia **minemon-2.18-1.21.11-neoforge.jar** e instale na pasta mods do cliente e do servidor, com GeckoLib 5.4.7 para NeoForge, Minecraft Java 1.21.11, NeoForge 21.11.48 e Java 21. Confirmei os metadados, a igualdade binária com o candidato desta execução e a [soma SHA-256](evidence/SHA256SUMS) após o download.

```
1dac50f2f0e750cc7f3b67beb252703d62061bf94c727e1d2b1a319c139230b1
```
