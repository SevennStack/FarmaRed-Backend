-- FarmaRed: datos de ejemplo (PostgreSQL)
-- Ejecutar una sola vez, después de que Flyway y el administrador inicial hayan arrancado.
-- Los usuarios de ejemplo empiezan en 101 para no chocar con el administrador que crea la aplicación.
-- Todos los datos son ficticios.
-- Las fechas se calculan desde el día en que se ejecuta, para que siempre haya
-- lotes vencidos, por vencer y vigentes.

BEGIN;

INSERT INTO sucursal (id, nombre, direccion) VALUES
    (1, 'Centro', 'Zona 1, Quetzaltenango'),
    (2, 'Norte', 'Zona 2, Quetzaltenango'),
    (3, 'Sur', 'Zona 5, Quetzaltenango'),
    (4, 'Occidente', 'Zona 3, Quetzaltenango');

INSERT INTO proveedor (id, nit, nombre, telefono) VALUES
    (1, '1000001-1', 'Distribuidora Ejemplo Uno', '5555-0101'),
    (2, '1000002-2', 'Laboratorio Ejemplo Dos', '5555-0102'),
    (3, '1000003-3', 'Suministros Ejemplo Tres', '5555-0103');

-- El último producto está dado de baja
INSERT INTO producto (id, codigo, nombre, presentacion, precio, categoria, requiere_receta, existencia_minima, activo) VALUES
    (1, 'MED-001', 'Amoxicilina 500 mg', 'Caja de 21 cápsulas', 48.00, 'Antibióticos', TRUE, 10, TRUE),
    (2, 'MED-002', 'Azitromicina 500 mg', 'Caja de 3 tabletas', 65.00, 'Antibióticos', TRUE, 5, TRUE),
    (3, 'MED-003', 'Paracetamol 500 mg', 'Caja de 20 tabletas', 15.00, 'Analgésicos', FALSE, 20, TRUE),
    (4, 'MED-004', 'Ibuprofeno 400 mg', 'Caja de 20 tabletas', 22.50, 'Analgésicos', FALSE, 20, TRUE),
    (5, 'MED-005', 'Losartán 50 mg', 'Caja de 30 tabletas', 85.00, 'Cardiovasculares', TRUE, 10, TRUE),
    (6, 'MED-006', 'Metformina 850 mg', 'Caja de 30 tabletas', 60.00, 'Antidiabéticos', TRUE, 10, TRUE),
    (7, 'MED-007', 'Omeprazol 20 mg', 'Caja de 14 cápsulas', 40.00, 'Gastrointestinales', FALSE, 10, TRUE),
    (8, 'MED-008', 'Loratadina 10 mg', 'Caja de 10 tabletas', 25.00, 'Antialérgicos', FALSE, 10, TRUE),
    (9, 'MED-009', 'Suero oral', 'Sobre de 27.9 g', 12.00, 'Gastrointestinales', FALSE, 20, TRUE),
    (10, 'MED-010', 'Vitamina C 500 mg', 'Frasco de 60 tabletas', 35.00, 'Vitaminas', FALSE, 10, TRUE),
    (11, 'MED-011', 'Alcohol en gel', 'Frasco de 250 ml', 18.00, 'Higiene', FALSE, 10, TRUE),
    (12, 'MED-012', 'Jarabe para la tos', 'Frasco de 120 ml', 30.00, 'Respiratorios', FALSE, 5, FALSE);

-- El administrador general lo crea la aplicación al arrancar (HU-01).
-- Todos usan la contraseña de prueba indicada en db/README.md
INSERT INTO usuario (id, nombre_completo, nombre_usuario, contrasena_cifrada, rol, activo, sucursal_id) VALUES
    (101, 'Ana López', 'gerente.centro', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'GERENTE', TRUE, 1),
    (102, 'Bruno García', 'cajero.centro', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'CAJERO', TRUE, 1),
    (103, 'Carla Méndez', 'bodeguero.centro', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'BODEGUERO', TRUE, 1),
    (104, 'Diego Pérez', 'gerente.norte', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'GERENTE', TRUE, 2),
    (105, 'Elena Ruiz', 'cajero.norte', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'CAJERO', TRUE, 2),
    (106, 'Fabio Soto', 'bodeguero.norte', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'BODEGUERO', TRUE, 2),
    (107, 'Gloria Díaz', 'gerente.sur', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'GERENTE', TRUE, 3),
    (108, 'Hugo Castillo', 'cajero.sur', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'CAJERO', TRUE, 3),
    (109, 'Irene Morales', 'bodeguero.sur', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'BODEGUERO', TRUE, 3),
    (110, 'Jorge Reyes', 'gerente.occidente', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'GERENTE', TRUE, 4),
    (111, 'Karla Vásquez', 'cajero.occidente', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'CAJERO', TRUE, 4),
    (112, 'Luis Ortiz', 'bodeguero.occidente', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'BODEGUERO', TRUE, 4),
    (113, 'Marta Fuentes', 'cajero.inactivo', '$2a$10$430iixz.sbJ6yOILxGKD9OHkvSQSUdFDXlOWCKC6T4GRPczwLCYTy', 'CAJERO', FALSE, 1);

-- Incluye lotes vencidos, uno agotado, y otros que vencen en 30 y en 31 días
-- para probar los límites de la alerta (RN-16)
INSERT INTO lote (id, numero, cantidad, costo, fecha_vencimiento, producto_id, sucursal_id, proveedor_id) VALUES
    (1, 'PAR-01', 0, 9.00, CURRENT_DATE + 20, 3, 1, 1),
    (2, 'PAR-02', 60, 9.00, CURRENT_DATE + 200, 3, 1, 1),
    (3, 'AMO-01', 18, 30.00, CURRENT_DATE + 25, 1, 1, 2),
    (4, 'OME-01', 35, 26.00, CURRENT_DATE + 300, 7, 1, 1),
    (5, 'IBU-02', 40, 14.00, CURRENT_DATE + 400, 4, 1, 1),
    (6, 'IBU-01', 6, 14.00, CURRENT_DATE - 10, 4, 1, 1),
    (7, 'SUE-01', 8, 7.00, CURRENT_DATE + 150, 9, 1, 3),
    (8, 'AZI-01', 12, 42.00, CURRENT_DATE + 180, 2, 2, 2),
    (9, 'VIT-01', 25, 22.00, CURRENT_DATE + 30, 10, 2, 3),
    (10, 'GEL-01', 30, 10.00, CURRENT_DATE + 31, 11, 2, 3),
    (11, 'PAR-03', 100, 9.00, CURRENT_DATE + 220, 3, 2, 1),
    (12, 'LOR-01', 40, 15.00, CURRENT_DATE + 250, 8, 3, 2),
    (13, 'PAR-04', 50, 9.00, CURRENT_DATE + 90, 3, 3, 1),
    (14, 'LOS-01', 30, 58.00, CURRENT_DATE + 365, 5, 3, 2),
    (15, 'AMO-02', 50, 30.00, CURRENT_DATE + 120, 1, 3, 2),
    (16, 'SUE-02', 90, 7.00, CURRENT_DATE + 270, 9, 4, 3),
    (17, 'MET-01', 45, 39.00, CURRENT_DATE + 330, 6, 4, 2),
    (18, 'PAR-03', 20, 9.00, CURRENT_DATE + 220, 3, 4, 1),
    (19, 'OME-02', 4, 26.00, CURRENT_DATE - 2, 7, 4, 1),
    (20, 'JAR-01', 5, 19.00, CURRENT_DATE + 60, 12, 1, 3);

INSERT INTO tarjeta_afiliacion (id, activa, numero_tarjeta) VALUES
    (1, TRUE, 'AF-0001'),
    (2, TRUE, 'AF-0002');

-- Las ventas son de días anteriores. La 5 está anulada
INSERT INTO venta (id, fecha_hora, subtotal, descuento, total, tarjeta_afiliacion_id, estado, cajero_id, sucursal_id) VALUES
    (1, CURRENT_DATE - 20 + TIME '10:15', 56.00, 0.00, 56.00, NULL, 'REGISTRADA', 102, 1),
    (2, CURRENT_DATE - 3 + TIME '09:20', 120.00, 0.00, 120.00, NULL, 'REGISTRADA', 102, 1),
    (3, CURRENT_DATE - 3 + TIME '11:05', 96.00, 9.60, 86.40, 1, 'REGISTRADA', 102, 1),
    (4, CURRENT_DATE - 3 + TIME '15:40', 200.00, 20.00, 180.00, 2, 'REGISTRADA', 102, 1),
    (5, CURRENT_DATE - 3 + TIME '16:10', 22.50, 0.00, 22.50, NULL, 'ANULADA', 102, 1),
    (6, CURRENT_DATE - 2 + TIME '10:30', 135.00, 0.00, 135.00, NULL, 'REGISTRADA', 105, 2),
    (7, CURRENT_DATE - 2 + TIME '14:00', 72.00, 0.00, 72.00, NULL, 'REGISTRADA', 105, 2),
    (8, CURRENT_DATE - 1 + TIME '12:25', 95.00, 0.00, 95.00, NULL, 'REGISTRADA', 108, 3),
    (9, CURRENT_DATE - 1 + TIME '17:45', 120.00, 12.00, 108.00, 1, 'REGISTRADA', 111, 4);

INSERT INTO receta (venta_id, numero_colegiado, nombre_paciente) VALUES
    (3, '12345', 'Paciente Ejemplo Uno'),
    (6, '23456', 'Paciente Ejemplo Dos');

INSERT INTO anulacion (venta_id, motivo, fecha_hora, gerente_id) VALUES
    (5, 'El cliente se equivocó de producto', CURRENT_DATE - 3 + TIME '16:25', 101);

-- La venta 1 conserva el precio anterior del paracetamol
INSERT INTO detalle_venta (id, venta_id, producto_id, cantidad, precio_unitario) VALUES
    (1, 1, 3, 4, 14.00),
    (2, 2, 3, 8, 15.00),
    (3, 3, 1, 2, 48.00),
    (4, 4, 7, 5, 40.00),
    (5, 5, 4, 1, 22.50),
    (6, 6, 2, 1, 65.00),
    (7, 6, 10, 2, 35.00),
    (8, 7, 11, 4, 18.00),
    (9, 8, 8, 2, 25.00),
    (10, 8, 3, 3, 15.00),
    (11, 9, 9, 10, 12.00);

-- La venta 2 tomó unidades de dos lotes, primero del que vence antes (RN-9)
INSERT INTO detalle_venta_lote (detalle_venta_id, lote_id, cantidad) VALUES
    (1, 1, 4),
    (2, 1, 5),
    (2, 2, 3),
    (3, 3, 2),
    (4, 4, 5),
    (5, 5, 1),
    (6, 8, 1),
    (7, 9, 2),
    (8, 10, 4),
    (9, 12, 2),
    (10, 13, 3),
    (11, 16, 10);

-- Un traslado en cada estado
INSERT INTO traslado (id, cantidad, estado, motivo_rechazo, producto_id, origen_id, destino_id) VALUES
    (1, 20, 'RECIBIDO', NULL, 3, 2, 4),
    (2, 30, 'SOLICITADO', NULL, 9, 4, 1),
    (3, 15, 'APROBADO', NULL, 1, 3, 1),
    (4, 10, 'ENVIADO', NULL, 10, 2, 3),
    (5, 35, 'RECHAZADO', 'Es casi toda la existencia de la sucursal', 4, 1, 2);

INSERT INTO cambio_estado_traslado (id, traslado_id, estado, fecha_hora, responsable_id) VALUES
    (1, 1, 'SOLICITADO', CURRENT_DATE - 6 + TIME '09:00', 110),
    (2, 1, 'APROBADO', CURRENT_DATE - 5 + TIME '10:00', 104),
    (3, 1, 'ENVIADO', CURRENT_DATE - 4 + TIME '11:00', 106),
    (4, 1, 'RECIBIDO', CURRENT_DATE - 3 + TIME '15:00', 112),
    (5, 2, 'SOLICITADO', CURRENT_DATE - 1 + TIME '09:30', 101),
    (6, 3, 'SOLICITADO', CURRENT_DATE - 2 + TIME '08:45', 101),
    (7, 3, 'APROBADO', CURRENT_DATE - 1 + TIME '10:20', 107),
    (8, 4, 'SOLICITADO', CURRENT_DATE - 4 + TIME '09:10', 107),
    (9, 4, 'APROBADO', CURRENT_DATE - 3 + TIME '09:50', 104),
    (10, 4, 'ENVIADO', CURRENT_DATE - 1 + TIME '13:15', 106),
    (11, 5, 'SOLICITADO', CURRENT_DATE - 2 + TIME '11:30', 104),
    (12, 5, 'RECHAZADO', CURRENT_DATE - 1 + TIME '08:30', 101);

INSERT INTO traslado_lote (traslado_id, lote_origen_id, lote_destino_id, cantidad) VALUES
    (1, 11, 18, 20);

-- El primero cuadra; al segundo le faltan Q7.00
INSERT INTO cierre_turno (id, fecha, efectivo_declarado, total_vendido, cajero_id, sucursal_id) VALUES
    (1, CURRENT_DATE - 3, 386.40, 386.40, 102, 1),
    (2, CURRENT_DATE - 2, 200.00, 207.00, 105, 2);

-- Los próximos registros continúan después de los de ejemplo
SELECT setval(pg_get_serial_sequence('sucursal', 'id'), (SELECT MAX(id) FROM sucursal));
SELECT setval(pg_get_serial_sequence('proveedor', 'id'), (SELECT MAX(id) FROM proveedor));
SELECT setval(pg_get_serial_sequence('producto', 'id'), (SELECT MAX(id) FROM producto));
SELECT setval(pg_get_serial_sequence('usuario', 'id'), (SELECT MAX(id) FROM usuario));
SELECT setval(pg_get_serial_sequence('lote', 'id'), (SELECT MAX(id) FROM lote));
SELECT setval(pg_get_serial_sequence('tarjeta_afiliacion', 'id'), (SELECT MAX(id) FROM tarjeta_afiliacion));
SELECT setval(pg_get_serial_sequence('venta', 'id'), (SELECT MAX(id) FROM venta));
SELECT setval(pg_get_serial_sequence('detalle_venta', 'id'), (SELECT MAX(id) FROM detalle_venta));
SELECT setval(pg_get_serial_sequence('traslado', 'id'), (SELECT MAX(id) FROM traslado));
SELECT setval(pg_get_serial_sequence('cambio_estado_traslado', 'id'), (SELECT MAX(id) FROM cambio_estado_traslado));
SELECT setval(pg_get_serial_sequence('cierre_turno', 'id'), (SELECT MAX(id) FROM cierre_turno));

COMMIT;
