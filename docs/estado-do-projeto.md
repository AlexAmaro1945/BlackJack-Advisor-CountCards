# Estado do projeto Blackjack Advisor

## Atualização de 16/12/2026: correções aos cálculos

Corrigido nesta ronda (pontos da revisão abaixo indicados entre parênteses):

- **BJ depois de split** (1): Ás + 10 numa mão separada é 21 normal e paga 1:1. O registo de resultados do split também passou a contar 1:1.
- **BJ do dealer** (2): a distribuição do dealer separa o natural do 21 normal. Com **peek**, os EV são condicionados a o dealer não ter BJ; com **ENHC**, o BJ do dealer leva doubles e splits; com **ENHC + OBO** só leva a aposta original. 8,8 vs 10 volta a ser Split (peek) e passa a Surrender/Hit em ENHC.
- **Splits** (3): re-split até 2, 3 ou 4 mãos, re-split de ases e hit em ases separados configuráveis. Cada mão retira as cartas do par e as suas próprias cartas; as cartas do par que saem nos re-splits também são retiradas.
- **Vantagem do jogador** (7): deixa de ser −0,5% + 0,5% × TC. É o EV da próxima ronda, somando todas as mãos iniciais possíveis com a melhor jogada, a partir das regras e do sapato (real no modo exato, estimado pela contagem no aproximado). Alimenta o Kelly e o "Next Hand Outlook".
- **Modo aproximado** (6): os EV vêm do motor exato sobre um sapato estimado a partir do running count e dos baralhos restantes (as tabelas inventadas foram removidas).
- **Estratégia e desvios** (8): tabelas de estratégia básica corrigidas (4-8 baralhos, S17/H17, DAS, surrender, ENHC) e Illustrious 18 completo + seguro + Fab 4. A análise mostra a jogada da tabela para o TC atual ao lado da melhor jogada por EV, e o EV do seguro com Ás à vista.
- **Regras novas** (9, em parte): pagamento do BJ (3:2, 6:5, 1:1), peek/ENHC/OBO, double em qualquer/9-11/10-11, máximo de mãos no split, RSA, hit em ases separados, surrender contra Ás (o "desistir" português não permite).
- **Técnico** (4, 5, 14, 15, 16): caches por análise (não crescem), cálculos numa thread à parte, probabilidades sempre em fração (0-1), validador com 4 cartas por rank por baralho (16 para os 10), reflexão e código morto removidos (`ApproxHandAnalysisEngine`, `GridAdvisorEngine`, `ExactGridAdvisorEngine`, `StrategyGridPanel`, `StrategyCell`).
- **Verificações** (17, em parte): `test/EngineChecks.java` compara com valores publicados (6D S17 DAS = −0,40%; H17 −0,22%; 6:5 −1,36%; ENHC −0,11%; LS +0,07%) e com a estratégia básica em todas as mãos de 2 cartas.

Aproximações que ficam (documentadas no código):

- No split, as cartas que as **outras** mãos compram não são retiradas do sapato de cada mão (efeito pequeno, maior com 1-2 baralhos).
- A vantagem do jogador retira as 3 cartas iniciais e depois usa probabilidades fixas dentro da mão (para ser rápida).
- Em ENHC + OBO, um double rebentado antes do BJ do dealer conta como se só perdesse a aposta original.
- Os índices do Illustrious 18 são os de multi-baralho; a tabela de estratégia básica é a de 4-8 baralhos (o EV do motor é que manda).

Feito depois: perfis de casino (10), aposta real por mão (13), registo de mãos sem aposta com comparação da banca, histórico de bancas com a lista de jogadas, menu do método de aposta com valores sugeridos a partir da banca inicial e avisos de risco (ver [metodos-de-aposta.md](metodos-de-aposta.md)), regra do seguro com recomendação e registo nas três bancas.

Por fazer: botão de resultado para surrender (11), guardar a hole card (12), ferramenta de build.

---

## Revisão original (16/12/2026, só leitura)

Revisão de `BlackJack_Final/BlackJack/src` (~6 600 linhas Java, Swing, sem dependências externas). Compila sem erros com `javac`. Nenhum ficheiro do projeto foi alterado.

## O que a app faz hoje

Uma janela "Blackjack Advisor" (Swing) onde, durante o jogo, o utilizador:

1. **Configura a mesa**: nº total de baralhos, S17/H17, DAS, surrender.
2. **Conta cartas** em dois modos (`CalculationMode`):
   - **Approx shoe from count**: botões +1/−1 (Hi‑Lo manual) e baralhos restantes introduzidos à mão → True Count.
   - **Exact composition**: o utilizador escreve as cartas vistas ("exposed cards") e a mão atual; a app guarda todas as cartas conhecidas e calcula RC/TC e a composição exata do sapato.
3. **Analisa a mão atual** (mão do jogador + upcard do dealer, em texto: `A,7`, `10 6`, `V,D,R`…), mostrando EV e W/P/L de Stand, Hit, Double, Split, Surrender e a melhor ação.
   - Modo exato → `ExactBlackjackEngine` (recursão exata sobre o sapato restante, com caches) + `ExactDealerEngine` (distribuição exata do dealer, S17/H17).
   - Modo aproximado → `ApproxHandAnalysisEngine` (estratégia básica + 6 desvios de índice, com probabilidades estimadas por tabelas heurísticas).
4. **Recomenda a aposta** (`BankrollManager`): Kelly fracionado (½ Kelly, variância 1,3) a partir da vantagem estimada, com limites (aposta mín./máx., % máx. da banca, step de ficha, edge mínima para jogar).
5. **Regista resultados da sessão**: botões Ganhei / Perdi / Push / Blackjack / Dobrei e ganhei/perdi/push / Split (2 mãos). Atualiza banca, lucro e estatísticas.
6. **Cash out** (para casinos que oferecem): compara a oferta com aposta × (1 + EV da melhor ação).
7. **Persistência**: grava regras, contagem, config de banca e estatísticas em `blackjack-advisor-session.properties` ao fechar/alterar.

## Estrutura

- `model/`: Card (rank 1‑10), Hand (soft/hard, par, BJ), Shoe (contagens por rank), Rules, Action, ActionOutcome, HandAnalysisResult, BetSizingConfig, BetDecision, SessionStats/Settlement/HandRecord, WagerResultType, StrategyCell.
- `strategy/`: motores exatos e aproximados, estratégia básica, desvios, contagem Hi‑Lo, ShoeFactory (sapato exato ou "equilibrado" a partir do RC), ShoeValidator, HandParser, BankrollManager, SettlementFactory.
- `persistence/`: AppState + AppStateRepository (.properties).
- `ui/`: MainFrame (controller central), CountPanel (toda a interface), StrategyGridPanel (grelha de estratégia).

## Problemas e limitações encontrados

### Corretude dos cálculos (motor exato)
1. **21 depois de split conta como blackjack 3:2.** `Hand.isBlackjack()` não verifica `splitHand`. Teste: A,A vs 6 (6 baralhos) dá EV de split +0,96, quando o valor real anda pelos +0,35–0,40. Também inflaciona split de 10s.
2. **Blackjack do dealer não é tratado à parte.** O dealer com A+10 é tratado como "21" normal:
   - um 21 de 3+ cartas do jogador empata contra blackjack do dealer (devia perder);
   - um blackjack do jogador empata contra um 21 de 3+ cartas do dealer (devia ganhar 3:2);
   - os EV não estão condicionados ao "peek" (dealer sem blackjack), e double/split perdem a aposta toda contra BJ (regra ENHC sem OBO). Resultado: 8,8 vs 10 recomenda Surrender em vez de Split, e 11 vs A desaconselha double.
3. **Split sem re‑split** e as duas mãos usam o mesmo sapato (aproximação).
4. **Caches nunca são limpas** (chave inclui a composição do sapato): a memória cresce ao longo da sessão.
5. Os cálculos correm na thread da UI (Split de A,A ≈ 0,6 s; pode bloquear a janela em mãos maiores).

### Modo aproximado e vantagem
6. `ApproxHandAnalysisEngine` e `GridAdvisorEngine` não calculam probabilidades: usam tabelas de percentagens inventadas com ajustes (ex.: +0,02 de EV para a ação recomendada, +0,12 para split). Os EV mostrados nesse modo não são fiáveis.
7. A vantagem do jogador (que alimenta a aposta) é sempre uma heurística: −0,5% + 0,5% × TC + pequenos ajustes por regra, mesmo no modo exato. Não reflete o pagamento do BJ, a penetração, etc.
8. A estratégia básica tem alguns desvios das tabelas padrão (ex.: soft doubles A,6 vs 3 e A,4 vs 4 em falta; 11 vs A sempre double; 6,6 sem DAS). Só 6 desvios de índice (falta o seguro, Illustrious 18 completo).

### Funcionalidade e regras
9. `Rules` só tem baralhos, H17, DAS, surrender. Faltam: pagamento do BJ (3:2/6:5), peek/ENHC/OBO, restrições de double (9‑11, 10‑11), tipo de surrender (incl. o "desistir" português que exclui o Ás), nº de re‑splits, RSA, hit em ases separados, penetração. `SettlementFactory` tem o 3:2 fixo no código.
10. Não há **perfis de casino** (guardar/escolher conjuntos de regras por casino).
11. Não há **seguro / even money** (nem a ação nem o registo do resultado). Surrender também não tem botão de resultado.
12. As cartas conhecidas do modo exato **não são guardadas** ao fechar (perde‑se o sapato); "End Current Hand" só junta a mão do jogador + upcard; a hole card e as cartas dos outros jogadores têm de ser escritas à mão como "exposed".
13. O resultado regista‑se com a **aposta recomendada**, não com a que foi realmente feita.
14. `ShoeValidator` usa um máximo de `decks × 20` por rank (devia ser 4/baralho, ou 16 para 10s); na prática o ShoeFactory apanha o erro depois.
15. Código morto: `StrategyGridPanel` e `ExactGridAdvisorEngine` não estão ligados à UI. Há também reflexão desnecessária para ler ranks/outcomes (ShoeValidator, ApproxHandAnalysisEngine, CountPanel).
16. Inconsistência de unidades: o motor exato devolve probabilidades em % (0‑100) e o aproximado em fração (0‑1); a UI tenta adivinhar.
17. Sem testes automáticos e sem ferramenta de build (só projeto IntelliJ); `out/` e `exportToHTML/` são artefactos.
