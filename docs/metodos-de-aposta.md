# Métodos de aposta na contagem de cartas

Pesquisa feita em 16/12/2026. Serve de base ao menu **Método de aposta** da app. Os números entre parênteses remetem para as fontes no fim.

## Em resumo

- Apostar mais só compensa quando há vantagem, e o valor certo depende da **vantagem** e da **banca**.
- O **Kelly** dá a aposta que faz crescer a banca mais depressa. Quase ninguém o usa inteiro, porque as quedas são enormes.
- **Meio Kelly** fica com 3/4 do crescimento e com muito menos quedas. É o método que a app recomenda.
- Mudar a aposta conforme se ganhou ou perdeu (Martingale e parecidos) não dá vantagem nenhuma. Por isso não está no menu.

## Os métodos

| Método | Como se aposta | Risco de a banca cair para metade | Na app |
|---|---|---|---|
| Kelly completo | banca × vantagem / variância | 50% | Sim, com aviso |
| Meio Kelly | metade disso | 12,5% | Sim, recomendado |
| Kelly a um quarto | um quarto disso | menos de 1% | Sim |
| Escada (*spread*) | 1, 2, 4, 8 unidades conforme a contagem sobe | depende da unidade | Sim |
| Aposta fixa só com vantagem | sempre o mesmo valor | depende do valor | Sim |
| Jogar todas as mãos com escada | o mínimo nas contagens más, mais nas boas | mais alto | Escada com vantagem mínima negativa |
| Progressões | conforme a mão anterior | alto | Não |

### Kelly e frações de Kelly

A aposta é `banca × vantagem / variância`. A variância de uma mão de blackjack anda por 1,30 (1). Com 1% de vantagem dá cerca de 0,77% da banca.

Se apostares uma fração *k* do Kelly e fores ajustando a aposta à banca (2):

- o crescimento é `2k − k²` do máximo: 75% com meio Kelly, 44% com um quarto;
- a probabilidade de a banca alguma vez cair para uma fração *a* é `a^(2/k − 1)`: para metade dá 50%, 12,5% e 0,8%;
- acima de 2 vezes o Kelly, a banca encolhe a longo prazo, mesmo com vantagem.

Thorp, que levou o Kelly para o blackjack, conta que a maioria dos jogadores e equipas prefere meio Kelly ou perto disso: com ele, a probabilidade de duplicar a banca antes de a ver cair para metade é de 8/9, contra 2/3 no Kelly completo (3). Chin e Ingenoso inclinam-se para algo entre um quarto e um terço (2).

### Escada pela contagem (*spread*)

Aposta-se uma unidade na primeira contagem com vantagem e sobe-se por degraus. Uma tabela publicada para 1 a 8 é 1, 2, 4 e 8 unidades com contagem verdadeira de +1, +2, +3 e +4 (4). Para 6 baralhos, S17 e 75% do sapato jogado, pede cerca de 580 unidades de banca para 5% de risco de ruína (4).

O Wizard of Odds acha que 1 a 15 já é o máximo razoável em 6 baralhos (5). Quanto maior a escada, mais se ganha, mas a banca oscila mais e o casino nota mais depressa.

### Esperar quando não há vantagem (*back-counting* ou *wonging*)

É o que a app faz quando diz **esperar**. Numa simulação pública com Hi-Lo, 6 baralhos e 300 unidades de banca (6):

- jogar sempre, com escada de 1 a 16: vantagem de +0,99%, mas ruína em 50% dos casos;
- entrar só com vantagem, com limite de meio Kelly: vantagem de +1,76% e ruína em 0,4%.

### Progressões

O Wizard of Odds simulou o Martingale com 255 $ de banca e 100 apostas: em quase 20% das sessões o dinheiro não chegou para a aposta seguinte. A conclusão é que mudar a aposta pelos resultados anteriores não altera nada a longo prazo (7).

## Outros conceitos

- **Risco de ruína** com apostas que nunca se ajustam: `e^(−2 × ganho médio × banca / variância)`, em valores por mão. É uma aproximação (8).
- **N0**: o número de mãos até o ganho esperado igualar um desvio-padrão, `variância / ganho médio²`. Para quem conta, são normalmente dezenas de milhares de mãos (9). Ou seja, umas centenas de mãos não dizem se um método é bom.

## Como a app calcula as sugestões

Parte da **banca inicial**, dos **limites da mesa** e das **regras**:

1. **Vantagem de cada contagem**: vem do motor da app. Com 6 baralhos e S17 dá −0,29% com contagem zero e +0,52% por cada ponto.
2. **Frequência de cada contagem**: aproximação normal, com 75% do sapato jogado. Foi comparada com 60 000 sapatos simulados: contagem de +2 ou mais em 16,1% das mãos, contra 15,5% na simulação.
3. **Vantagem mínima**: `0,65 × mínimo da mesa / banca`, e nunca menos de 0,5%. Abaixo disso, a aposta mínima é mais do dobro do Kelly.
4. **Apostas**: no Kelly, a máxima é a que o método manda com 3% de vantagem. Na escada e na aposta fixa, a unidade é escolhida para dar o risco de meio Kelly. Se a banca não chegar para uma escada de 8, sugere uma mais curta.
5. **Limite por mão**: o dobro do que a aposta máxima pesa na banca inicial.
6. **Risco**: qualquer combinação de valores é convertida na fração de Kelly equivalente, e daí sai a probabilidade de a banca cair para metade.

A fórmula do risco foi comparada com 1 500 bancas simuladas por método, com 5000 € numa mesa de 5 € a 500 €:

| Método | Simulação | Fórmula |
|---|---|---|
| Kelly a um quarto | 0,1% | 0,5% |
| Meio Kelly | 10,5% | 10,1% |
| Kelly completo | 36,7% | 45,4% |
| Escada | 11,8% | 10,1% |
| Aposta fixa | 11,0% | 11,5% |

### Limites

- As contas supõem uma contagem sem erros e a jogada certa em todas as mãos. Na prática o risco é maior.
- Com uma banca pequena, o mínimo da mesa já passa do que qualquer método manda. Nesse caso os métodos ficam quase iguais, e a app diz que banca faria falta.
- Nem todos os casinos deixam ficar sentado sem apostar.

## Fontes

1. [Wizard of Odds, variância no blackjack](https://wizardofodds.com/games/blackjack/variance/)
2. [W. Chin e M. Ingenoso, *Risk Formulæ for Proportional Betting* (2006)](https://condor.depaul.edu/~wchin/riskpaper.pdf)
3. [E. O. Thorp, *The Kelly Criterion in Blackjack, Sports Betting, and the Stock Market* (2006)](https://gwern.net/doc/statistics/decision/2006-thorp.pdf)
4. [Casino News Daily, escadas para quem só joga com vantagem](https://www.casinonewsdaily.com/blackjack-guide/bet-spreads-wonging-style-play/)
5. [Wizard of Odds, Hi-Lo](https://wizardofodds.com/games/blackjack/card-counting/high-low/)
6. [Simulação de Monte Carlo de Hi-Lo (projeto pessoal no GitHub)](https://github.com/Nic0lasmurat0re/blackjack-card-counting)
7. [Wizard of Odds, sistemas de apostas](https://wizardofodds.com/gambling/betting-systems/)
8. [BlackjackPilot, gestão de banca](https://blackjackpilot.com/blog/blackjack-bankroll-strategy)
9. [GamblingCalc, variância e N0](https://gamblingcalc.com/casino/blackjack-variance-calculator/) (lido só no resumo da pesquisa, não na página)
