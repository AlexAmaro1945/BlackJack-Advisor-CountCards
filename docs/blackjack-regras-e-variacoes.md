# Blackjack: regras e variações (referência para o projeto)

Pesquisa de 16/12/2026. Valores de vantagem da casa são aproximados (jogo de 6 baralhos, estratégia básica perfeita) e somam-se de forma aproximadamente aditiva.

## 1. Regras base

- **Objetivo:** ficar mais perto de 21 do que o dealer sem passar. Cada jogador joga só contra o dealer.
- **Valores:** 2–10 pelo valor facial; J, Q, K = 10; Ás = 1 ou 11. Mão **soft** = tem um Ás contado como 11 (ex.: A‑6 = soft 17); **hard** = sem Ás a 11.
- **Distribuição:** cada jogador recebe 2 cartas viradas para cima; o dealer recebe 1 carta aberta (upcard) e, conforme a regra, 1 carta fechada (hole card) ou nenhuma.
- **Blackjack (natural):** Ás + carta de 10 nas duas primeiras cartas. Paga tradicionalmente 3:2. Bate um 21 de 3+ cartas. Blackjack contra blackjack = empate (push).
- **Ações do jogador:** Hit (pedir), Stand (ficar), Double (dobrar a aposta e receber exatamente 1 carta), Split (separar um par em duas mãos com aposta igual), Surrender (desistir e recuperar metade), Insurance (seguro).
- **Dealer:** joga de forma fixa, sem decisões: pede até 16, fica em 17+ (variação no soft 17, ver abaixo).
- **Resultados:** passar de 21 (bust) perde logo, mesmo que o dealer também rebente depois. Vitória normal paga 1:1; empate devolve a aposta.
- **Seguro:** só quando o upcard é Ás. Aposta lateral até metade da aposta, paga 2:1 se o dealer tiver blackjack. "Even money" é o seguro tomado com blackjack. Para quem não conta cartas é sempre mau (vantagem da casa ~7% em 6 baralhos); para quem conta Hi‑Lo, passa a compensar a partir de True Count ≈ +3.

## 2. Variações de regras e efeito na vantagem da casa

Sinal + = pior para o jogador; − = melhor.

| Regra | Efeito aproximado |
|---|---|
| Blackjack paga 6:5 em vez de 3:2 | **+1,4%** (a pior regra comum) |
| Blackjack paga 1:1 | +2,3% |
| Blackjack paga 2:1 (promoções) | −2,3% |
| Dealer pede no soft 17 (H17) vs fica (S17) | +0,2% |
| Double after split (DAS) permitido | −0,14% |
| Double só em 10‑11 | +0,2% |
| Double só em 9‑11 | +0,1% |
| Double em qualquer número de cartas | −0,2% (raro) |
| Late surrender (depois do peek) | −0,07% (S17) / −0,08% (H17) |
| Early surrender (antes do peek, vs 10 e Ás) | −0,6% a −0,4% (raríssimo) |
| Resplit de ases (RSA) permitido | −0,05% a −0,08% |
| Hit em ases separados | −0,2% (raro) |
| Re‑split limitado a 2 mãos (vs até 4) | +0,03% |
| Sem hole card (ENHC), perde‑se tudo vs BJ | +0,11% |
| ENHC mas OBO (só se perde a aposta original) | ≈ igual ao jogo americano com peek |
| Charlie de 5/6/7 cartas ganha automaticamente | −0,15% / −0,03% / −0,01% (5/6/7) |
| Penetração do sapato | 0 para estratégia básica, mas decisiva para a contagem |

**Número de baralhos** (efeito vs 1 baralho, aproximado): 2 baralhos +0,32%, 4 +0,48%, 6 +0,54%, 8 +0,58%. Menos baralhos favorece o jogador e torna cada carta mais "pesada" na contagem.

**Jogos típicos:** 6 baralhos, S17, DAS, late surrender, 3:2 ≈ 0,26–0,30% de vantagem da casa. 6 baralhos H17 DAS 3:2 sem surrender ≈ 0,62%. Os mesmos com 6:5 ≈ 1,9–2,0%.

## 3. Hole card vs no hole card (detalhe importante para a app)

- **Americano (peek):** o dealer recebe a hole card e, com Ás ou 10 à vista, espreita. Se tiver blackjack, a mão acaba logo e o jogador só perde a aposta original (nunca chegou a dobrar/separar).
- **ENHC (European No Hole Card):** o dealer só tira a 2.ª carta depois de os jogadores jogarem. Se fizer blackjack, o jogador perde também as apostas extra de double e split. Consequência na estratégia: **não dobrar 11 contra 10, não separar A‑A e 8‑8 contra 10 ou Ás** (estratégia muda).
- **OBO (Original Bets Only):** sem hole card mas devolve‑se o dinheiro de double/split se o dealer tiver blackjack. Na prática é estrategicamente equivalente ao jogo com peek.
- Isto afeta os motores de EV: numa mesa com peek, o EV das ações deve ser **condicionado a o dealer não ter blackjack**; em ENHC não.

## 4. Regulamento português (Portaria n.º 1364/2001, Anexo I)

Regras do "black‑jack" nos casinos portugueses à data da portaria (podem ter havido alterações posteriores e cada casino pode ter despacho próprio; convém confirmar na mesa):

- 4 ou 6 baralhos de 52 cartas, sapato (sabot) (n.º 3‑4).
- Dealer recebe a 2.ª carta fechada (n.º 17). A portaria não diz explicitamente se o dealer espreita.
- Dealer **fica em todos os 17, incluindo soft 17 (S17)**; pede com 16 ou menos (n.º 6, 19).
- Blackjack paga **3:2**; BJ vs BJ = empate; 21 com 2 cartas após split conta como 21 normal e paga 1:1 (n.º 20‑21).
- Seguro até metade da aposta, paga 2:1; even money permitido (n.º 33‑34).
- **Double só em 9, 10 ou 11** nas duas primeiras cartas (n.º 29); **DAS permitido** em 9‑11 (n.º 31).
- Split de quaisquer duas cartas de igual valor; ases separados recebem só 1 carta; **re‑split permitido**, sem limite indicado (n.º 26‑27).
- **"Desistir":** perde metade da aposta, antes de o dealer tirar cartas e **só se o upcard não for Ás** (n.º 36). Funciona como late surrender, exceto contra Ás.
- Prémio especial: 6‑7‑8 do mesmo naipe ou três 7 pagam 3x (n.º 35). Jackpot opcional baseado em ases (n.º 38‑50).

## 5. Variantes de jogo conhecidas

- **Spanish 21:** baralhos espanhóis sem os 10 (ficam figuras). Compensado com regras liberais (21 do jogador ganha sempre, double em qualquer nº de cartas, bónus 5‑cartas/6‑7‑8/7‑7‑7, late surrender, double rescue). Casa ≈ 0,4–0,8%. A contagem Hi‑Lo precisa de ajuste (há menos 10s).
- **Free Bet Blackjack:** double grátis em 9‑11 e splits grátis (exceto 10s); em troca, dealer com 22 empata com todas as mãos não rebentadas. Casa ≈ 1%.
- **Blackjack Switch:** duas mãos, pode trocar a 2.ª carta entre elas; BJ paga 1:1 e dealer 22 empata. Casa ≈ 0,6%.
- **Double Exposure:** ambas as cartas do dealer à vista; dealer ganha empates; BJ paga 1:1. Casa ≈ 0,7%.
- **Pontoon (britânico):** ambas as cartas do dealer fechadas; "twist/stick/buy"; 5 cartas ≤21 ganham. Regras e nomes diferentes.
- **Super Fun 21, Blackjack 6:5 de 1 baralho, Infinite Blackjack, Power Blackjack (sem 9 e 10), Lightning Blackjack:** variantes de casinos/online com pagamentos alterados; normalmente piores para o jogador.
- **Apostas laterais:** Perfect Pairs, 21+3 (poker com as 2 cartas do jogador + upcard), Lucky Ladies, Buster Blackjack, Royal Match, Match the Dealer, Hot 3. Casa tipicamente 3–10%, mas algumas são contáveis com sistemas próprios.

## 6. Pontos relevantes para a contagem de cartas

- Contagem Hi‑Lo: 2‑6 = +1, 7‑9 = 0, 10‑A = −1. True Count = Running Count / baralhos restantes.
- Cada +1 de True Count vale ~+0,5% para o jogador. O "pivot" para ter vantagem num jogo de 0,5% de casa fica por volta de TC +1 a +2.
- **Illustrious 18 / Fab 4** (desvios por TC): seguro em TC ≥ +3; 16 vs 10 ficar em TC ≥ 0; 15 vs 10 ficar em TC ≥ +4; 10‑10 vs 5/6 separar em TC +5/+4; etc. Os índices mudam com H17/S17 e nº de baralhos.
- Fatores que mais pesam no lucro do contador: **penetração** (quanto do sapato é distribuído antes de baralhar), spread de apostas permitido, nº de baralhos, e regras (3:2, S17, DAS, surrender).
- Baralhadoras contínuas (CSM) anulam a contagem.

## 7. Comparação rápida com o modelo atual do projeto

`model/Rules.java` cobre: número de baralhos, H17/S17, DAS, surrender (sim/não). Regras que a pesquisa mostra serem relevantes e que ainda não estão modeladas:

- pagamento do blackjack (3:2 / 6:5 / 1:1)
- hole card / peek vs ENHC vs OBO
- restrições de double (qualquer, 9‑11, 10‑11)
- tipo de surrender (late, early, "desistir" português que exclui o Ás)
- resplit (máximo de mãos), resplit de ases, hit em ases separados
- penetração do sapato

Fontes: Portaria n.º 1364/2001 (diariodarepublica.pt), Wizard of Odds / Las Vegas Advisor (efeitos de regras, conhecimento geral), blackjack-tutor.pages.dev, casino.org, Wikipedia (Blackjack).
