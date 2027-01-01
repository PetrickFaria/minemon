# Auditoria de animações do Minemon 2.25

A base da auditoria é a 2.24, commit `a82b4abcbdc9368e7ccd568e61cf52c0bb2d27c0` da branch `port/minemon-1.21.11-neoforge`. O port mantém o Minecraft Java 1.21.11, o NeoForge 21.11.48, o GeckoLib 5.4.7 e o Java 21.

O inventário dos recursos processados identificou 433 espécies registradas, três formas alternativas e 5.908 clipes. `tools/audit_animation_roster.py` exporta o manifesto, a hierarquia dos rigs e as trilhas de cada espécie em CSV e JSON.

O cenário `-PclientSmokeTest -PclientSmokeAnimationAudit` abre um mundo local, renderiza grupos de Pokémon e registra as trilhas escolhidas pelo controlador e a amplitude de movimento de cada rig. O relatório contém uma linha por cenário e por Pokémon. A opção `-PanimationAuditScreenshots=true` captura quadros do cliente. A suíte `audit` do GitHub Actions divide esse cenário pelo catálogo. A triagem por articulação determina quais trechos verificar no vídeo.

## Primeiro lote de desenvolvimento

| Espécies | Trilhas trabalhadas |
| --- | --- |
| Lugia e Ho-Oh | Voo parado, voo normal e voo rápido, com cadências distintas, flexão nas juntas distais e contramovimento de pescoço e cauda |
| Starly e Staravia | Três estados de voo, com passadas diferentes e mobilidade de cabeça e cauda |
| Woobat e Swoobat | Três estados de voo, com flexão dos segmentos das asas, movimentos de tronco e cabeça e articulação de orelhas e cauda no Swoobat |
| Yanmega | Três estados de voo, com os pares de asas em fases diferentes e uma ondulação pequena na cauda |
| Poliwrath | Repouso aquático, natação e natação rápida, com propulsão coordenada de braços, pernas, pés e dedos |
| Wooper e Quagsire | Três estados aquáticos, com ondulações de cauda, compensação de tronco e nado adequado aos membros de cada rig |
| Regice | Repouso, caminhada e corrida. A caminhada e a corrida têm passadas distintas e flexão nas pernas e nos pés. |

As alterações são aplicadas aos recursos processados. A comparação semântica com o JAR publicado da 2.24 encontrou 33 clipes modificados. As trilhas de Zapdos, Mewtwo, Ceruledge e Gyarados são equivalentes às da 2.24. Os modelos, as texturas e o manifesto de espécies são idênticos.
