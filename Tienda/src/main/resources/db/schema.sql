CREATE TABLE IF NOT EXISTS roles (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(30) NOT NULL,
    CONSTRAINT uq_roles_nombre UNIQUE (nombre)
);

CREATE TABLE IF NOT EXISTS usuarios (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password VARCHAR(255) NOT NULL,
    version_sesion BIGINT NOT NULL DEFAULT 0,
    rol_id BIGINT NOT NULL,
    CONSTRAINT uq_usuarios_email UNIQUE (email),
    CONSTRAINT fk_usuarios_rol FOREIGN KEY (rol_id) REFERENCES roles(id)
);

CREATE TABLE IF NOT EXISTS categorias (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(50) NOT NULL,
    CONSTRAINT uq_categorias_nombre UNIQUE (nombre)
);

CREATE TABLE IF NOT EXISTS plataformas (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(30) NOT NULL,
    CONSTRAINT uq_plataformas_nombre UNIQUE (nombre)
);

CREATE TABLE IF NOT EXISTS juegos (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    titulo VARCHAR(150) NOT NULL,
    descripcion TEXT,
    precio DECIMAL(10, 2) NOT NULL,
    stock INT NOT NULL,
    imagen_url VARCHAR(255),
    fecha_lanzamiento DATE,
    CONSTRAINT chk_juegos_precio CHECK (precio >= 0),
    CONSTRAINT chk_juegos_stock CHECK (stock >= 0)
);

CREATE TABLE IF NOT EXISTS juego_categoria (
    juego_id BIGINT NOT NULL,
    categoria_id BIGINT NOT NULL,
    PRIMARY KEY (juego_id, categoria_id),
    CONSTRAINT fk_juego_categoria_juego FOREIGN KEY (juego_id) REFERENCES juegos(id),
    CONSTRAINT fk_juego_categoria_categoria FOREIGN KEY (categoria_id) REFERENCES categorias(id)
);

CREATE TABLE IF NOT EXISTS juego_plataforma (
    juego_id BIGINT NOT NULL,
    plataforma_id BIGINT NOT NULL,
    PRIMARY KEY (juego_id, plataforma_id),
    CONSTRAINT fk_juego_plataforma_juego FOREIGN KEY (juego_id) REFERENCES juegos(id),
    CONSTRAINT fk_juego_plataforma_plataforma FOREIGN KEY (plataforma_id) REFERENCES plataformas(id)
);

CREATE TABLE IF NOT EXISTS consultas_soporte (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    asunto VARCHAR(120) NOT NULL,
    mensaje VARCHAR(2000) NOT NULL,
    fecha_creacion DATETIME(6) NOT NULL
);

SET @gamehub_migracion = IF(
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE()
        AND table_name = 'usuarios' AND column_name = 'version_sesion'),
    'DO 0',
    'ALTER TABLE usuarios ADD COLUMN version_sesion BIGINT NOT NULL DEFAULT 0'
);
PREPARE gamehub_migracion FROM @gamehub_migracion;
EXECUTE gamehub_migracion;
DEALLOCATE PREPARE gamehub_migracion;

CREATE TABLE IF NOT EXISTS pedidos (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    numero VARCHAR(35) NOT NULL,
    usuario_id BIGINT NOT NULL,
    creado_en DATETIME(6) NOT NULL,
    confirmado_en DATETIME(6),
    total DECIMAL(14, 2) NOT NULL,
    estado VARCHAR(12) NOT NULL,
    CONSTRAINT uq_pedidos_numero UNIQUE (numero),
    CONSTRAINT fk_pedidos_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id),
    CONSTRAINT chk_pedidos_total CHECK (total >= 0),
    CONSTRAINT chk_pedidos_estado CHECK (estado IN ('PENDIENTE','CONFIRMADO','RECHAZADO','CANCELADO')),
    CONSTRAINT chk_pedidos_confirmacion CHECK ((estado = 'CONFIRMADO' AND confirmado_en IS NOT NULL) OR
        (estado <> 'CONFIRMADO' AND confirmado_en IS NULL)),
    INDEX ix_pedidos_usuario_fecha (usuario_id, creado_en, id),
    INDEX ix_pedidos_estado_fecha (estado, creado_en),
    INDEX ix_pedidos_confirmacion (estado, confirmado_en)
);

CREATE TABLE IF NOT EXISTS detalle_pedido (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    pedido_id BIGINT NOT NULL,
    juego_id BIGINT NOT NULL,
    titulo VARCHAR(150) NOT NULL,
    plataformas TEXT NOT NULL,
    imagen_url VARCHAR(255),
    cantidad INT NOT NULL,
    stock_cotizado INT NOT NULL,
    precio_unitario DECIMAL(10, 2) NOT NULL,
    subtotal DECIMAL(14, 2) NOT NULL,
    CONSTRAINT uq_detalle_pedido_juego UNIQUE (pedido_id, juego_id),
    CONSTRAINT fk_detalle_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id),
    CONSTRAINT fk_detalle_juego FOREIGN KEY (juego_id) REFERENCES juegos(id),
    CONSTRAINT chk_detalle_cantidad CHECK (cantidad BETWEEN 1 AND 100 AND stock_cotizado >= cantidad),
    CONSTRAINT chk_detalle_importes CHECK (precio_unitario >= 0 AND subtotal = precio_unitario * cantidad),
    INDEX ix_detalle_juego (juego_id)
);

CREATE TABLE IF NOT EXISTS pagos (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    pedido_id BIGINT NOT NULL,
    referencia VARCHAR(36) NOT NULL,
    importe DECIMAL(14, 2) NOT NULL,
    procesado_en DATETIME(6) NOT NULL,
    metodo VARCHAR(20) NOT NULL,
    estado VARCHAR(10) NOT NULL,
    CONSTRAINT fk_pagos_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id),
    CONSTRAINT uq_pagos_referencia UNIQUE (referencia),
    CONSTRAINT uq_pagos_pedido_metodo UNIQUE (pedido_id, metodo),
    CONSTRAINT chk_pagos_importe CHECK (importe >= 0),
    CONSTRAINT chk_pagos_metodo CHECK (metodo IN ('CREDITO_PRUEBA','DEBITO_PRUEBA')),
    CONSTRAINT chk_pagos_estado CHECK (estado IN ('APROBADO','RECHAZADO')),
    INDEX ix_pagos_estado (estado)
);

CREATE TABLE IF NOT EXISTS licencias_digitales (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    detalle_id BIGINT NOT NULL,
    unidad INT NOT NULL,
    codigo VARCHAR(24) NOT NULL,
    CONSTRAINT uq_licencias_codigo UNIQUE (codigo),
    CONSTRAINT uq_licencias_detalle_unidad UNIQUE (detalle_id, unidad),
    CONSTRAINT fk_licencias_detalle FOREIGN KEY (detalle_id) REFERENCES detalle_pedido(id),
    CONSTRAINT chk_licencias_unidad CHECK (unidad BETWEEN 1 AND 100)
);

CREATE TABLE IF NOT EXISTS tokens_recuperacion (
    usuario_id BIGINT NOT NULL PRIMARY KEY,
    hash_token VARCHAR(64) NOT NULL,
    emitido_en DATETIME(6) NOT NULL,
    vence_en DATETIME(6) NOT NULL,
    CONSTRAINT fk_token_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE,
    CONSTRAINT uq_token_hash UNIQUE (hash_token),
    CONSTRAINT chk_token_fechas CHECK (vence_en > emitido_en)
);
