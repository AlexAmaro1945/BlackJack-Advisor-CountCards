# Blackjack Advisor

Aplicação Java/Swing de apoio à contagem de cartas (Hi‑Lo) e à decisão de jogadas no blackjack, com análise por EV (modo exato pela composição do Shoe, ou aproximado pela contagem), gestão de banca (Kelly fracionado), registo da sessão e Banca.

Objetivo: um programa interativo que se adapte a diferentes regras e casinos.

## Correr

```bash
javac -encoding UTF-8 -d out $(find src -name '*.java')
java -cp out Main
```

Requer Java 17+.

## Verificações dos cálculos

```bash
javac -encoding UTF-8 -d out $(find src test -name '*.java')
java -cp out EngineChecks
```

Compara o motor com valores publicados (vantagem da casa por regra, EV de splits) e com a tabela de estratégia básica, célula a célula.

## Documentação

- [docs/estado-do-projeto.md](docs/estado-do-projeto.md): o que está feito, limitações e bugs conhecidos (primeira versão).
- [docs/blackjack-regras-e-variacoes.md](docs/blackjack-regras-e-variacoes.md): regras do blackjack e variações, incluindo o regulamento português.
