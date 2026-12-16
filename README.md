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

1. **Ecrã inicial** (sempre o primeiro ao abrir): o perfil do casino, o método de jogo (contagem Hi-Lo ou cartas exatas) e as regras: baralhos, S17/H17, pagamento do blackjack, hole card (peek / ENHC / OBO), double, split, DAS, surrender, re-split e hit em ases, cash out, e a configuração da banca (banca inicial, apostas mín./máx., ficha, vantagem mínima, % máxima da banca). Há regras de partida (casino português, Las Vegas, europeu sem hole card) e a opção de começar uma banca nova.
2. **Mesa**: contagem (Hi-Lo ou cartas exatas), mão atual e jogada recomendada com o EV de cada ação, banca, próxima aposta, registo de resultados e estatísticas. O botão **Rules** no cabeçalho volta ao ecrã inicial.

### Perfis de casino

Em **O meu casino** crias perfis com o nome que quiseres. Cada perfil guarda as regras, os limites de aposta, a ficha e o cash out desse casino. Se mudares alguma coisa com um perfil escolhido, fica guardada nele ao entrar na mesa (ou em "Guardar alterações"). A banca e o método de jogo não fazem parte do perfil. Os perfis ficam em `~/.blackjack-advisor/profiles.properties`.

### Histórico de bancas

**Nova banca…** (na mesa) ou **Começar banca nova** (no ecrã inicial) começam outra banca do zero e deixam guardar a atual com um nome. Em **Histórico** vês cada banca guardada: lucro, estatísticas, comparação e a lista de jogadas (data, casino, indicação da app, aposta, resultado e banca). Cada uma fica num ficheiro em `~/.blackjack-advisor/bancas/`.

### Registar mãos com ou sem aposta

Todas as mãos se podem registar, mesmo quando a app diz para esperar. O interruptor **Apostei nesta mão** (e o valor) diz se houve dinheiro na mesa:

- com aposta, conta na banca e nas estatísticas da sessão, pelo valor indicado;
- sem aposta, a banca não muda e a mão conta só para a comparação.

O cartão **Regras ou não: a diferença** compara a tua banca com a que terias só segundo as regras e com a que terias apostando em todas as mãos (a aposta mínima quando a app diz para esperar). A indicação da app fica fixa quando dizes se apostaste ou analisas a mão, para as cartas dessa mão não a alterarem.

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
