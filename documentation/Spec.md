Analiza el proyecto actual y genera el plan de implementacion inicial.

Desarrollo de api de Productos.

Necesitamos crear una api en el repositorio que existe, vamos a utilizar java springboot como lenguaje base y una base de datos local SQLLITE.

Como endpoints vamos a tener una consulta de stock general (basada en paginado limitando en 100 el tama;o del paginado. y Utilizando RSQL), alta de producto (irrepetible, clave primaria), modificacion de un producto en base a su SKU, borrado logico (pausa de producto), busqueda de producto por SKU, Busqueda de producto por usuario.
Tambien en el alta vamos a tener que tener en cuenta que el producto puede existir pero se este queriendo dar el alta logica (activacion nuevamente de producto)
Definir contratos para cliente que utilice la api.

En aspectos generales debemos manejar un rate limit en request a la api, validar condicion de carrera (Idempotencia) en las altas o modificaciones de entidades (productos). 
Manejar una respuesta asincronica dando un estado en proceso en las altas o modificaciones o en proceso que luego se podra consultar mediante el get, una clase de estados intermedios de la solicitud.

Defini los contratos (interfaces) primero y luego genera los briefs
para cada sub-agente en orden de dependencia.
