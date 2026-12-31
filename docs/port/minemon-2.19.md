# Minemon 2.19

Minecraft Java 1.21.11, NeoForge 21.11.48, Java 21 e GeckoLib 5.4.7.

## Treinador e Master Ball

O limite total usa a progressão já existente do treinador. Um Pokémon ocupa capacidade desde a captura até a perda definitiva, mesmo guardado fora do inventário do jogador. O índice do servidor reserva um único espaço para liberações, incluindo quando o Pokémon ativo está em uma dimensão diferente ou em um chunk descarregado. Recolher o companheiro libera o espaço ativo. Ovos vinculados do PokéC e a eclosão de ovos incubados também aguardam espaço. Ao liberar um Pokémon selvagem guardado na Master Ball, ele volta ao estado selvagem e deixa de ocupar capacidade.

A Master Ball usa o UUID original, um registro de captura com token e o serializador da entidade com o contexto de registros do NeoForge. O servidor guarda o estado da captura no mundo e recusa tokens já usados, empilhados, destruídos ou em conflito com uma entidade presente. Uma remoção de armazenamento mantém os vínculos baseados em UUID. A destruição confirmada encerra o registro e publica `StoredMobDestroyedEvent` para integrações. O KraftCity recebe o encerramento nos registros residencial e profissional. Trabalhadores vinculados devem ser liberados na dimensão do vínculo.

O descarte por dano do item, a expiração natural, a morte explícita da entidade-item e a limpeza de inventário do Minecraft são entradas de perda definitiva. Um mod que implemente destruição própria pode chamar `PokeballItem.destroyStored` com o item antes de descartá-lo. Um desaparecimento de causa desconhecida conserva o registro. Capturas legadas entram na contagem quando o servidor encontra a Pokébola. Um save antigo com mais de um companheiro solto precisa recolher os excedentes antes de liberar outro. A reprodução natural ainda exige dois companheiros do mesmo dono no mundo. O limite novo impede esse cruzamento pelo fluxo normal de liberação, mas ovos já incubados continuam disponíveis. A verificação contra duplicação cobre o jogo e o salvamento normais. Não foi simulada interrupção do disco durante uma gravação.

## Regressões investigadas

- **Gyarados**. A rotina consultava o estado de água antes do primeiro tick preencher o cache de fluidos da entidade carregada. O save continha o estado de sono correto. O primeiro tick agora restaura os dados de fluido antes de reavaliar o sono aquático salvo. O comando Seguir continua acordando o companheiro. [Reabertura no NeoForge](evidence/2.19/neoforge-reopen.txt)
- **Voltorb e Blastoise**. No Minecraft 1.21.11 a margem do projétil cresce a cada tick até seu máximo. Se a posição seguinte já estiver dentro da margem expandida, o teste de cruzamento da borda pode perder a colisão. A variante anterior falhou nos dois casos controlados e a versão corrigida passou. O novo teste de sobreposição mantém o alvo autorizado, o alcance, a verificação dos blocos e o evento de impacto do NeoForge. [Trechos da trajetória](evidence/2.19/projectile-segments.txt) · [Antes](evidence/2.19/projectiles-before.txt) · [Depois](evidence/2.19/projectiles-after.txt)
- **Mundo Forge de referência**. A execução do código 2.18 confirmou o ataque de Voltorb e Blastoise e o sono de Gyarados no catálogo. A suíte de referência registrou divergências de movimentação de outras espécies. O cliente completou a descida, o amanhecer e a segunda noite. [Servidor](evidence/2.19/forge-server.txt) · [Cliente](evidence/2.19/forge-client.txt)

## Repetições no Actions

A primeira execução trouxe uma regressão no carregamento do modo Seguir. Restaurei a aplicação do comando salvo. A rodada seguinte confirmou as três espécies investigadas e registrou duas outras falhas. Zapdos pousou com a lateral da caixa sobre um degrau e seu centro sem apoio. A IA de sono agora procura um piso ao alcance do corpo e termina a descida com resolução de colisões. O teste de incubação anterior esperava a eclosão com os pais ativos. O teste atualizado confirma que o ovo aguarda e eclode uma única vez depois do recolhimento. [Falhas registradas](evidence/2.19/earlier-actions.txt) · [Repetição dirigida](evidence/2.19/ledge-and-incubation.txt)

## KraftCity

Validação com o JAR oficial 1.2.50. Um Aquarista nível 5 manteve a vaga ocupada durante o armazenamento, reapareceu com o UUID e inventário originais e liberou a vaga após a destruição por lava. Também houve um teste com `residenciasaldeoes:soldier_zombie`, uma entidade registrada pelo KraftCity. Uma cópia de mundo com a Master Ball num baú foi aberta por outro processo de servidor dedicado, que confirmou o registro, o nível, o mesmo posto e a liberação. [Testes com KraftCity](evidence/2.19/kraftcity-and-trainer.txt) · [Reinício dedicado](evidence/2.19/kraftcity-restart.txt)

A captura tradicional também passou no cliente e preservou a Pokébola ocupada após reabertura. [Captura e reabertura](evidence/2.19/capture-client.txt)

## Distribuição

A revisão de código `5353cd47bc83571ce974e379fb94b171ae3297a1` concluiu a inicialização do cliente com 151 espécies e 2.267 clipes, 176 testes unitários e 176 testes obrigatórios de servidor. O catálogo final passou nas 151 espécies. As execuções locais e do Actions usaram trajetórias independentes. [Catálogo final A/B](evidence/2.19/actions/comparison.csv) · [Suíte final](evidence/2.19/actions/server.txt) · [Reabertura do Gyarados na revisão publicada](evidence/2.19/neoforge-release-reopen.txt)

O arquivo é **minemon-2.19-1.21.11-neoforge.jar**. O SHA-256 do JAR baixado corresponde ao publicado pelo Actions. [Artefato do GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53022819008/artifacts/18352988552) · [SHA-256](evidence/2.19/SHA256SUMS) · [Comparação dos recursos empacotados](evidence/2.19/assets.txt)
