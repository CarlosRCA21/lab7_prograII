package editor.io;


public class ArchivoTruncadoException extends EdtException {

    private static final long serialVersionUID = 1L;

    public ArchivoTruncadoException(String mensaje) {
        super(mensaje);
    }

    public ArchivoTruncadoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
