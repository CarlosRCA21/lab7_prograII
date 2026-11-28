
package model;

public class Run{
     public static final int NEGRITA = 1;
    public static final int CURSIVA = 2;
    public static final int SUBRAYADO = 4;
    public static final int TACHADO = 8;

    private int inicio;
    private int longitud;
    private String fuente;
    private int tamano;
    private int banderas;
    private int rojo;
    private int verde;
    private int azul;

    public Run(int inicio, int longitud, String fuente, int tamano, int banderas, int rojo, int verde, int azul){
        this.inicio = inicio;
        this.longitud = longitud;
        this.fuente = fuente;
        this.tamano = tamano;
        this.banderas = banderas;
        this.rojo = rojo;
        this.verde = verde;
        this.azul = azul;
    }

    public boolean mismoFormato(Run otro){
        return fuente.equals(otro.fuente)
                && tamano == otro.tamano
                && banderas == otro.banderas
                && rojo == otro.rojo
                && verde == otro.verde
                && azul == otro.azul;
    }

    public boolean esNegrita(){
        return (banderas & NEGRITA) != 0;
    }

    public boolean esCursiva(){
        return (banderas & CURSIVA) != 0;
    }

    public boolean esSubrayado(){
        return (banderas & SUBRAYADO) != 0;
    }

    public boolean esTachado(){
        return (banderas & TACHADO) != 0;
    }

    public int getInicio(){
        return inicio;
    }

    public int getLongitud(){
        return longitud;
    }

    public void setLongitud(int longitud){
        this.longitud = longitud;
    }

    public String getFuente(){
        return fuente;
    }

    public int getTamano(){
        return tamano;
    }

    public int getBanderas(){
        return banderas;
    }

    public int getRojo(){
        return rojo;
    }

    public int getVerde(){
        return verde;
    }

    public int getAzul(){
        return azul;
    }

    @Override
    public boolean equals(Object obj){
        if(!(obj instanceof Run)){
            return false;
        }
        Run otro = (Run) obj;
        return inicio == otro.inicio && longitud == otro.longitud && mismoFormato(otro);
    }

    @Override
    public int hashCode(){
        return inicio * 31 + longitud;
    }
}
