# language: es
Característica: Transacciones PSE vía API de Wompi
  Como comercio afiliado a Wompi
  Quiero crear y consultar transacciones PSE con firma de integridad y acceptance_token
  Para garantizar cobros PSE satisfactorios en Sandbox

  Antecedentes:
    Dado que el comercio obtiene un acceptance_token válido

  @happyPath @pse @smoke
  Escenario: Crear transacción PSE aprobada en Sandbox (banco 1)
    Dado crea una transacción PSE por 150000 centavos con banco "1" y referencia única
    Cuando el código de estado debe ser 201
    Entonces el estado de la transacción debe ser "PENDING"
    Y el identificador de la transacción debe estar presente
    Y la respuesta debe contener el campo "data.reference"

  @happyPath @pse
  Escenario: Flujo completo PSE - crear y consultar la transacción
    Dado crea una transacción PSE por 150000 centavos con banco "1" y referencia única
    Cuando el código de estado debe ser 201
    Y consulta la transacción creada
    Entonces el código de estado debe ser 200
    Y el estado de la transacción debe ser uno de "PENDING,APPROVED"
    Y la respuesta debe contener el campo "data.id"

  @happyPath @pse
  Escenario: Crear transacción PSE declinada en Sandbox (banco 2)
    Cuando crea una transacción PSE por 150000 centavos con banco "2" y referencia única
    Entonces el código de estado debe ser 201
    Y el estado de la transacción debe ser uno de "PENDING,DECLINED"

  @alternatePath @pse @regression
  Esquema del escenario: Rechazar transacción PSE con datos inválidos - <caso>
    Dado crea una transacción PSE con alteración "<alteracion>"
    Cuando el código de estado debe ser uno de "400,422"
    Entonces la respuesta debe contener un error de negocio

    Ejemplos:
      | caso                         | alteracion     |
      | Firma de integridad inválida | firma_invalida |
      | Sin acceptance_token         | sin_token      |
      | Acceptance_token inválido    | token_invalido |
      | Monto inválido               | monto_cero     |
      | Datos incompletos del pagador | sin_banco      |

  @alternatePath @pse @regression
  Escenario: Consultar transacción inexistente retorna no encontrado
    Cuando consulta la transacción inexistente "trx-inexistente-qa-000001"
    Entonces el código de estado debe ser 404
