package model;

/*
 * Métodos de aposta para quem conta cartas (ver docs/metodos-de-aposta.md).
 *
 * As progressões (Martingale e parecidas) ficam de fora de propósito: mudam a
 * aposta conforme se ganhou ou perdeu, e isso não dá vantagem nenhuma.
 */
public enum BettingMethod {
    KELLY_QUARTER("Kelly a um quarto", Type.KELLY, 0.25,
            "Aposta proporcional à vantagem e à banca, com um quarto do valor do Kelly. O mais calmo: cresce devagar e cai pouco."),
    KELLY_HALF("Meio Kelly", Type.KELLY, 0.50,
            "Igual, com metade do valor do Kelly. Cerca de 3/4 do crescimento máximo, com quedas muito menores."),
    KELLY_FULL("Kelly completo", Type.KELLY, 1.00,
            "O crescimento mais rápido em teoria, mas com quedas enormes. Um erro na contagem já te põe a apostar demais."),
    SPREAD("Escada pela contagem", Type.SPREAD, 0.50,
            "Começas na aposta mínima e sobes por degraus (1, 2, 4, 8…) a cada +0.5% de vantagem, cerca de +1 na contagem. Fácil de seguir de cabeça."),
    FLAT("Aposta fixa", Type.FLAT, 0.50,
            "Sempre o mesmo valor, e só quando há vantagem. O mais simples e discreto, mas ganha menos.");

    public enum Type { KELLY, SPREAD, FLAT }

    private final String label;
    private final Type type;
    private final double kellyFraction;
    private final String description;

    BettingMethod(String label, Type type, double kellyFraction, String description) {
        this.label = label;
        this.type = type;
        this.kellyFraction = kellyFraction;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public Type getType() {
        return type;
    }

    /*
     * Nos métodos Kelly é a fração usada em cada aposta. Nos outros é o risco
     * (equivalente em Kelly) que as apostas sugeridas tentam não passar.
     */
    public double getKellyFraction() {
        return kellyFraction;
    }

    public String getDescription() {
        return description;
    }
}
