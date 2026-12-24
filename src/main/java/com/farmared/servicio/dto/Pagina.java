package com.farmared.servicio.dto;

import java.util.List;

public record Pagina<T>(List<T> contenido, long totalElementos, int totalPaginas, int pagina, int tamanio) {
}
