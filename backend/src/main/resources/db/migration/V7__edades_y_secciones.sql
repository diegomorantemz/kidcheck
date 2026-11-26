-- Rangos de edad por sección y secciones faltantes para la demo.
-- Los valores son configurables desde el panel; estos son los valores iniciales.

ALTER TABLE seccion
    ADD COLUMN edad_minima SMALLINT UNSIGNED NOT NULL DEFAULT 6 AFTER tolerancia_minutos,
    ADD COLUMN edad_maxima SMALLINT UNSIGNED NOT NULL DEFAULT 18 AFTER edad_minima,
    ADD CONSTRAINT chk_seccion_edad CHECK (edad_minima <= edad_maxima);

UPDATE seccion SET edad_minima = 9,  edad_maxima = 12 WHERE grado = '5';
UPDATE seccion SET edad_minima = 10, edad_maxima = 13 WHERE grado = '6';

INSERT INTO seccion
    (id_periodo, grado, letra, hora_limite_ingreso, tolerancia_minutos, edad_minima, edad_maxima)
SELECT p.id_periodo, x.grado, x.letra,
       CASE WHEN x.grado IN ('5', '6') THEN '08:00:00' ELSE '07:45:00' END,
       30, x.edad_minima, x.edad_maxima
FROM periodo_escolar p
JOIN (
    SELECT '1' AS grado, 'A' AS letra, 6 AS edad_minima, 8 AS edad_maxima
    UNION ALL SELECT '2', 'A', 7, 9
    UNION ALL SELECT '3', 'A', 8, 10
    UNION ALL SELECT '4', 'A', 9, 11
    UNION ALL SELECT '5', 'B', 10, 12
    UNION ALL SELECT '6', 'A', 11, 13
) x
WHERE p.id_colegio = 1
  AND p.estado = 'activo'
  AND NOT EXISTS (
      SELECT 1 FROM seccion s
       WHERE s.id_periodo = p.id_periodo
         AND s.grado = x.grado
         AND s.letra = x.letra
  );
