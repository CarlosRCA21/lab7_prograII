
package model;

public class Parrafo{
    public static final int IZQUIERDA = 0;
    public static final int CENTRO = 1;
    public static final int DERECHA = 2;
    public static final int JUSTIFICADO = 3;

    public static final int SIN_LISTA = 0;
    public static final int VINETA = 1;
    public static final int NUMERADA = 2;

    private int inicio;
    private int alineacion;
    private float interlineado;
    private int tipoLista;

    public Parrafo(int inicio, int alineacion, float interlineado, int tipoLista){
        this.inicio = inicio;
        this.alineacion = alineacion;
        this.interlineado = interlineado;
        this.tipoLista = tipoLista;
    }

    public int getInicio(){
        return inicio;
    }

    public int getAlineacion(){
        return alineacion;
    }

    public float getInterlineado(){
        return interlineado;
    }

    public int getTipoLista(){
        return tipoLista;
    }

    @Override
    public boolean equals(Object obj){
        if(!(obj instanceof Parrafo)){
            return false;
        }
        Parrafo otro = (Parrafo) obj;
        return inicio == otro.inicio
                && alineacion == otro.alineacion
                && interlineado == otro.interlineado
                && tipoLista == otro.tipoLista;
    }

    @Override
    public int hashCode(){
        return inicio * 31 + alineacion;
    }
}
