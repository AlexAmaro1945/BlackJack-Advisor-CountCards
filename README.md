# Blackjack Advisor

Aplicação Java/Swing de apoio à contagem de cartas (Hi‑Lo) e à decisão de jogadas no blackjack, com análise por EV (modo exato pela composição do Shoe, ou aproximado pela contagem), gestão de banca (Kelly fracionado), registo da sessão e Banca.

Objetivo: um programa interativo que se adapte a diferentes regras e casinos.

## Correr

```bash
javac -encoding UTF-8 -d out $(find src -name '*.java')
java -cp out Main
```

Requer Java 17+.

## Como funciona

1. **Ecrã de regras** (sempre o primeiro ao abrir): baralhos, S17/H17, pagamento do blackjack, hole card (peek / ENHC / OBO), double, split, DAS, surrender, re-split e hit em ases, cash out, e a configuração da banca (banca inicial, apostas mín./máx., ficha, vantagem mínima, % máxima da banca). Há perfis rápidos (casino português, Las Vegas, europeu sem hole card).
2. **Mesa**: contagem (Hi-Lo ou cartas exatas), mão atual e jogada recomendada com o EV de cada ação, banca, próxima aposta, registo de resultados e estatísticas. O botão **Rules** no cabeçalho volta ao ecrã de regras.

Tudo (regras, banca, estatísticas, contagem e cartas vistas) é gravado em `~/.blackjack-advisor/session.properties` a cada alteração e ao fechar, por isso a configuração mantém-se de uma vez para a outra, seja qual for a pasta de onde a app é lançada. Se existir o ficheiro antigo `blackjack-advisor-session.properties` na pasta atual, é lido uma vez.

| Ecrã de regras | Mesa |
|---|---|
| ![Ecrã de regras](docs/screenshots/ecra-regras.png) | ![Mesa](docs/screenshots/mesa.png) |

## Verificações dos cálculos

```bash
javac -encoding UTF-8 -d out $(find src test -name '*.java')
java -cp out EngineChecks
```

Compara o motor com valores publicados (vantagem da casa por regra, EV de splits) e com a tabela de estratégia básica, célula a célula.

## Documentação

- [docs/estado-do-projeto.md](docs/estado-do-projeto.md): o que está feito, limitações e bugs conhecidos (primeira versão).
- [docs/blackjack-regras-e-variacoes.md](docs/blackjack-regras-e-variacoes.md): regras do blackjack e variações, incluindo o regulamento português.
