-- SysBiblio seed script (self-contained: schema + sample data)
-- Schema matches the tables Hibernate generates (ddl-auto=update) exactly.
-- Default ADMIN credentials:  admin@uni.edu / Admin123*
-- Sample USUARIO credentials: ana.garcia@uni.edu / Usuario123*, luis.perez@uni.edu / Usuario123*
-- BCrypt hashes below were generated with Spring Security's BCryptPasswordEncoder.

CREATE DATABASE IF NOT EXISTS sysbiblio;
USE sysbiblio;

DROP TABLE IF EXISTS prestamos;
DROP TABLE IF EXISTS libros;
DROP TABLE IF EXISTS usuarios;

CREATE TABLE `usuarios` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `apellido` varchar(255) NOT NULL,
  `codigo_universitario` varchar(255) DEFAULT NULL,
  `email` varchar(255) NOT NULL,
  `fecha_registro` datetime(6) NOT NULL,
  `nombre` varchar(255) NOT NULL,
  `password` varchar(255) NOT NULL,
  `rol` enum('ADMIN','USUARIO') NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKkfsp0s1tflm1cwlj8idhqsad0` (`email`),
  UNIQUE KEY `UKpx1ypv6mresm8l9ayvi8dfnnt` (`codigo_universitario`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `libros` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` bit(1) NOT NULL,
  `anio_publicacion` int DEFAULT NULL,
  `autor` varchar(255) NOT NULL,
  `categoria` varchar(255) NOT NULL,
  `editorial` varchar(255) DEFAULT NULL,
  `isbn` varchar(255) NOT NULL,
  `stock_disponible` int NOT NULL,
  `stock_total` int NOT NULL,
  `titulo` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK278ekmuxh4b6i98mqypvacdcu` (`isbn`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `prestamos` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `estado` enum('ACTIVO','DEVUELTO','VENCIDO') NOT NULL,
  `fecha_devolucion` datetime(6) DEFAULT NULL,
  `fecha_limite` datetime(6) NOT NULL,
  `fecha_prestamo` datetime(6) NOT NULL,
  `observaciones` varchar(255) DEFAULT NULL,
  `libro_id` bigint NOT NULL,
  `usuario_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKqwwlmlxm19mwwnpng9945iy3` (`libro_id`),
  KEY `FKeqd1t799y0x5ck9mdeltepy1w` (`usuario_id`),
  CONSTRAINT `FKeqd1t799y0x5ck9mdeltepy1w` FOREIGN KEY (`usuario_id`) REFERENCES `usuarios` (`id`),
  CONSTRAINT `FKqwwlmlxm19mwwnpng9945iy3` FOREIGN KEY (`libro_id`) REFERENCES `libros` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Usuarios: 1 ADMIN + 2 USUARIO
INSERT INTO usuarios (id, activo, apellido, codigo_universitario, email, fecha_registro, nombre, password, rol) VALUES
  (1, b'1', 'Administrador', 'ADM001', 'admin@uni.edu', '2026-01-05 09:00:00', 'Admin', '$2a$10$feW/ISGLc1LAQ7SiDX0f9eYVOZgB2PMG9DINnLJVjKbJzPxAtHaNC', 'ADMIN'),
  (2, b'1', 'Garcia', 'UNI2024001', 'ana.garcia@uni.edu', '2026-02-10 09:00:00', 'Ana', '$2a$10$GBlio38Zn8GKTXJFcFdUoOVjrouFIwP1APRNJgnStAY5RFePOYQ.G', 'USUARIO'),
  (3, b'1', 'Perez', 'UNI2024002', 'luis.perez@uni.edu', '2026-02-11 09:00:00', 'Luis', '$2a$10$vz9EvtNrkezYvphY/fM5FOvm93JDE7oog/cMUy2IAEvCAQVa7oHZy', 'USUARIO');

-- Libros: stock_disponible already reflects the ACTIVO prestamos below
-- (libro 1: 5 total - 1 activo = 4; libro 2: 3 total - 1 activo = 2; libro 3 devuelto, sin descuento)
INSERT INTO libros (id, activo, anio_publicacion, autor, categoria, editorial, isbn, stock_disponible, stock_total, titulo) VALUES
  (1, b'1', 1967, 'Gabriel Garcia Marquez', 'Literatura', 'Sudamericana', '9788420474588', 4, 5, 'Cien anos de soledad'),
  (2, b'1', 1943, 'Antoine de Saint-Exupery', 'Literatura', 'Reynald & Hitchcock', '9780156012195', 2, 3, 'El principito'),
  (3, b'1', 2018, 'Cay Horstmann', 'Informatica', 'Pearson', '9780135166307', 4, 4, 'Java: The Complete Reference'),
  (4, b'1', 2020, 'Yuval Noah Harari', 'Historia', 'Harper', '9780062316097', 2, 2, 'Sapiens'),
  (5, b'1', 2019, 'Robert C. Martin', 'Informatica', 'Prentice Hall', '9780132350884', 0, 1, 'Clean Code');

-- Prestamos: 2 ACTIVO + 1 DEVUELTO (consistent with stock above)
INSERT INTO prestamos (id, estado, fecha_devolucion, fecha_limite, fecha_prestamo, observaciones, libro_id, usuario_id) VALUES
  (1, 'ACTIVO', NULL, '2026-12-15 09:00:00', '2026-12-01 09:00:00', NULL, 1, 2),
  (2, 'ACTIVO', NULL, '2026-12-19 09:00:00', '2026-12-05 09:00:00', 'Prestamo de ejemplo', 2, 3),
  (3, 'DEVUELTO', '2026-11-10 09:00:00', '2026-11-15 09:00:00', '2026-11-01 09:00:00', 'Devuelto a tiempo', 3, 2);
