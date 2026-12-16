# Blackjack Advisor

Aplicação Java/Swing de apoio à contagem de cartas (Hi‑Lo) e à decisão de jogadas no blackjack, com análise por EV (modo exato pela composição do Shoe, ou aproximado pela contagem), gestão de banca (vários métodos de aposta), registo da sessão e Banca.

Objetivo: um programa interativo que se adapte a diferentes regras e casinos.

## Correr

```bash
javac -encoding UTF-8 -d out $(find src -name '*.java')
java -cp out Main
```

Requer Java 17+.

## Como funciona

1. **Ecrã inicial** (sempre o primeiro ao abrir): o perfil do casino, o método de jogo (contagem Hi-Lo ou cartas exatas) e as regras: baralhos, S17/H17, pagamento do blackjack, hole card (peek / ENHC / OBO), double, split, DAS, surrender, seguro, re-split e hit em ases, cash out, a banca inicial, os limites da mesa e o método de aposta. Há regras de partida (casino português, Las Vegas, europeu sem hole card) e a opção de começar uma banca nova.
2. **Mesa**: contagem (Hi-Lo ou cartas exatas), mão atual e jogada recomendada com o EV de cada ação, banca, próxima aposta, registo de resultados e estatísticas. O botão **Rules** no cabeçalho volta ao ecrã inicial.

### Perfis de casino

Em **O meu casino** crias perfis com o nome que quiseres. Cada perfil guarda as regras, os limites de aposta, a ficha e o cash out desse casino. Se mudares alguma coisa com um perfil escolhido, fica guardada nele ao entrar na mesa (ou em "Guardar alterações"). A banca e o método de jogo não fazem parte do perfil. Os perfis ficam em `~/.blackjack-advisor/profiles.properties`.

### Método de aposta

Em **Escolher método de aposta…** (ecrã inicial) ou **Método de aposta…** (cartão Banca, na mesa) escolhes entre Kelly a um quarto, meio Kelly, Kelly completo, escada pela contagem e aposta fixa. A app calcula tudo a partir da banca inicial e dos limites da mesa: apostas mínima e máxima, vantagem mínima para jogar (EV), limite por mão, risco e ganho esperado.

Podes mudar qualquer valor. Se ficar mais arriscado do que o sugerido, a app avisa e explica porquê, mas passam a ser as tuas regras: cumpri-las conta como jogar bem. Se ficares com os sugeridos, eles acompanham as mudanças na banca inicial e nos limites da mesa.

A pesquisa, as fontes e as contas estão em [docs/metodos-de-aposta.md](docs/metodos-de-aposta.md).

### Histórico de bancas

**Nova banca…** (no topo da mesa), **Guardar esta e começar outra…** (no histórico) ou **Começar banca nova** (no ecrã inicial) começam outra banca do zero e deixam guardar a atual com um nome. Em **Histórico de bancas** (no topo da mesa e do ecrã inicial) vês cada banca guardada: as três bancas (jogar bem, jogar mal e total), estatísticas e a lista de jogadas (data, casino, indicação da app, aposta, resultado e banca). Cada uma fica num ficheiro em `~/.blackjack-advisor/bancas/`.

### Registar mãos com ou sem aposta

Em **Registar resultado** o campo **Apostei** já vem com o valor que a app manda (0 quando diz para esperar). Se apostaste outro valor, muda-o; 0 quer dizer que não apostaste. Depois carrega no resultado da mão. A app compara o valor com o método e mostra três bancas, todas a começar no mesmo valor:

- **Jogar bem**: apostaste o valor certo no momento certo, como o método manda;
- **Jogar mal**: apostaste a mais, a menos, ou quando devias esperar;
- **Total**: a tua banca real. O lucro total é a soma dos outros dois. Uma mão sem aposta não mexe em nenhuma. O cartão **As tuas apostas** mostra os pormenores e a banca que terias se seguisses sempre o método. A indicação da app fica fixa quando mudas o valor ou analisas a mão, para as cartas dessa mão não a alterarem.

### Seguro

A regra **Seguro (insurance)** liga-se ou desliga-se nas regras da mesa e fica guardada no perfil do casino. Paga 2:1 e custa até metade da aposta. Quando o dealer mostra Ás, a análise diz se deves tomar ou recusar, com a probabilidade e o EV: compensa quando há mais de 1/3 de hipóteses de a outra carta do dealer ser um 10. Nas cartas exatas usa as cartas que faltam no sapato; na contagem Hi-Lo usa o sapato estimado, o que dá cerca de TC +3 com 6 ou 8 baralhos. Com blackjack e pagamento 3:2, é a mesma decisão do *even money*.

Em **Registar resultado** aparece então o quadro do seguro: escreve quanto puseste, ou carrega em **Metade**. O seguro é julgado à parte da aposta principal: se a app o recomendava, o lucro vai para jogar bem; se não, para jogar mal. Se o resultado da mão não chegar para saber se o seguro foi pago, a app pergunta se o dealer tinha blackjack.

## Verificações dos cálculos

```bash
javac -encoding UTF-8 -d out $(find src test -name '*.java')
java -cp out EngineChecks
```

Compara o motor com valores publicados (vantagem da casa por regra, EV de splits) e com a tabela de estratégia básica, célula a célula.

## Documentação

- [docs/estado-do-projeto.md](docs/estado-do-projeto.md): o que está feito, limitações e bugs conhecidos (primeira versão).
- [docs/metodos-de-aposta.md](docs/metodos-de-aposta.md): métodos de aposta na contagem de cartas, com fontes, e como a app calcula as sugestões.
- [docs/blackjack-regras-e-variacoes.md](docs/blackjack-regras-e-variacoes.md): regras do blackjack e variações, incluindo o regulamento português.
