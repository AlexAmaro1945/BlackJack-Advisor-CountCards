package model;

/*
 * Limites da mesa: quanto o casino deixa apostar e o valor da ficha mais pequena.
 */
public record TableLimits(double min, double max, double chip) {
}
