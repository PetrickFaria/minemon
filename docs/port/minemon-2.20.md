# Reprodução no Minemon 2.20

Minecraft Java 1.21.11, NeoForge 21.11.48, Java 21 e GeckoLib 5.4.7.

1. Deixe ativo um Pokémon seu, adulto, saudável, acordado e em modo Seguir ou Livre. Dê um petisco compatível com a espécie dele para aparecerem os corações.
2. Coloque na mão secundária a Pokébola com outro Pokémon seu, adulto, saudável e com o intervalo de reprodução concluído.
3. Com um petisco compatível com o Pokémon guardado na mão principal, agache-se e clique com o botão direito no Pokémon ativo.
4. O ovo aparece em um local seco e livre perto dele. A incubação leva 12.000 ticks. Recolha o Pokémon ativo para abrir a vaga de eclosão e mantenha espaço na capacidade total de captura.

O parceiro continua na Pokébola. O servidor registra o intervalo de reprodução dele no mundo, vinculado ao mesmo UUID e token de captura. Trocar a Pokébola de mão, recarregar o mundo ou copiar o item não reinicia o intervalo. Com a configuração padrão, o intervalo dura 6.000 ticks. As regras de linhagem, raridade e espécies impedidas continuam valendo.

Para formar um ovo é preciso ter capacidade para um futuro filhote. O ovo em incubação não aumenta a contagem de capturas. A eclosão confere novamente a capacidade total e a vaga ativa. Se o treinador preencher uma dessas vagas durante a incubação, o ovo pronto aguarda. Se outro mod vetar o nascimento, o ovo permite uma nova tentativa.

## Validação

O teste de servidor usa os dois petiscos pela interação do jogador. Verifica petisco incompatível, capacidade cheia, falta de espaço, criação de um único ovo, intervalo persistido, cópia de Pokébola, eclosão bloqueada pelo Pokémon ativo e eclosão bloqueada pela capacidade total mesmo depois do recolhimento.

Os [nove testes dirigidos](evidence/2.20/breeding-server.txt) passaram. A [distribuição](https://github.com/PetrickFaria/minemon/actions/runs/53031120254) executou 176 testes unitários, [177 testes obrigatórios de servidor](evidence/2.20/distribution-server.txt) e a inicialização do cliente.

## Download

O arquivo do [GitHub Actions](https://github.com/PetrickFaria/minemon/actions/runs/53031120254/artifacts/18357426258) foi compilado de `54a5226072a67ad31b091850e4969d12e4d7fa0c`. A cópia para download direto está em um commit dedicado. O servidor respondeu HTTP 200 com tipo `application/octet-stream`, e o arquivo baixado corresponde byte a byte ao artefato do Actions.

[Baixar minemon-2.20-1.21.11-neoforge.jar](https://raw.githubusercontent.com/PetrickFaria/minemon/ef25fabbebf30a79806822b4c317b14613b83a5d/minemon-2.20-1.21.11-neoforge.jar) · [SHA-256](evidence/2.20/SHA256SUMS)
