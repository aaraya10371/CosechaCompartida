package cosecha.servidor.datos;

import cosecha.modelo.EstadoIntercambio;
import cosecha.modelo.Intercambio;
import java.util.ArrayList;
import java.util.List;

public class IntercambioRepositorio extends RepositorioMemoria<Intercambio> {

    private static final long serialVersionUID = 1L;

    public List<Intercambio> listarActivos(long idUsuario) {
        List<Intercambio> resultado = new ArrayList<>();
        for (Intercambio i : registros.values()) {
            if (i.esParticipante(idUsuario) && i.getEstado() == EstadoIntercambio.PENDIENTE_ENTREGA) {
                resultado.add(i);
            }
        }
        ordenarRecientes(resultado);
        return resultado;
    }

    public List<Intercambio> listarHistorial(long idUsuario) {
        List<Intercambio> lista = new ArrayList<>();
        for (Intercambio i : registros.values()) {
            if (i.esParticipante(idUsuario) && i.getEstado() != EstadoIntercambio.PENDIENTE_ENTREGA) {
                lista.add(i);
            }
        }
        lista.sort((a, b) -> b.getFechaReferencia().compareTo(a.getFechaReferencia()));
        return lista;
    }

    public boolean existePorPublicacion(long idPublicacion) {
        for (Intercambio i : registros.values()) {
            if (i.getPropuestaAceptada().getPublicacion().getId() == idPublicacion) {
                return true;
            }
        }
        return false;
    }

    public void actualizar(Intercambio intercambio) {
        registros.put(intercambio.getId(), intercambio);
    }
}
