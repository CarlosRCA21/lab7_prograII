/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package editor.io;

public class EdtException extends Exception {

    private static final long serialVersionUID = 1L;

    public EdtException(String mensaje) {
        super(mensaje);
    }

    public EdtException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
