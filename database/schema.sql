-- Esquema relacional de Cosecha Compartida (Apache Derby / JDBC)

CREATE TABLE usuarios (
    id BIGINT NOT NULL GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre_completo VARCHAR(120) NOT NULL,
    correo_electronico VARCHAR(160) NOT NULL UNIQUE,
    hash_contrasena VARCHAR(120) NOT NULL,
    sal_contrasena VARCHAR(120) NOT NULL,
    zona VARCHAR(120) NOT NULL,
    fecha_creacion TIMESTAMP NOT NULL
);

CREATE TABLE publicaciones (
    id BIGINT NOT NULL GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_cultivador BIGINT NOT NULL,
    alimento VARCHAR(120) NOT NULL,
    descripcion VARCHAR(500) NOT NULL,
    categoria VARCHAR(30) NOT NULL,
    cantidad DECIMAL(10, 2) NOT NULL,
    unidad VARCHAR(30) NOT NULL,
    zona VARCHAR(120) NOT NULL,
    preferencias VARCHAR(255) NOT NULL,
    fecha_limite DATE NOT NULL,
    estado VARCHAR(30) NOT NULL,
    fecha_creacion TIMESTAMP NOT NULL,
    CONSTRAINT fk_publicacion_usuario FOREIGN KEY (id_cultivador) REFERENCES usuarios(id)
);

CREATE TABLE propuestas (
    id BIGINT NOT NULL GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_publicacion BIGINT NOT NULL,
    id_proponente BIGINT NOT NULL,
    alimento_ofrecido VARCHAR(120) NOT NULL,
    cantidad_ofrecida DECIMAL(10, 2) NOT NULL,
    unidad VARCHAR(30) NOT NULL,
    mensaje VARCHAR(400) NOT NULL,
    estado VARCHAR(30) NOT NULL,
    fecha_creacion TIMESTAMP NOT NULL,
    CONSTRAINT fk_propuesta_publicacion FOREIGN KEY (id_publicacion) REFERENCES publicaciones(id),
    CONSTRAINT fk_propuesta_usuario FOREIGN KEY (id_proponente) REFERENCES usuarios(id)
);

CREATE TABLE intercambios (
    id BIGINT NOT NULL GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_propuesta BIGINT NOT NULL UNIQUE,
    alimento_publicado VARCHAR(120) NOT NULL,
    cantidad_publicada DECIMAL(10, 2) NOT NULL,
    unidad_publicada VARCHAR(30) NOT NULL,
    alimento_ofrecido VARCHAR(120) NOT NULL,
    cantidad_ofrecida DECIMAL(10, 2) NOT NULL,
    unidad_ofrecida VARCHAR(30) NOT NULL,
    lugar_entrega VARCHAR(255) NOT NULL,
    fecha_entrega TIMESTAMP NOT NULL,
    fecha_creacion TIMESTAMP NOT NULL,
    fecha_cierre TIMESTAMP,
    confirmacion_cultivador BOOLEAN NOT NULL,
    confirmacion_proponente BOOLEAN NOT NULL,
    estado VARCHAR(30) NOT NULL,
    CONSTRAINT fk_intercambio_propuesta FOREIGN KEY (id_propuesta) REFERENCES propuestas(id)
);
