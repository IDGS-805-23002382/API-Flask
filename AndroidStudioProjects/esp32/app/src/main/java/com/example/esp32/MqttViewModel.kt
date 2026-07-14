package com.example.esp32

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import com.hivemq.client.mqtt.mqtt5.Mqtt5Client
import com.hivemq.client.mqtt.mqtt5.message.publish.Mqtt5Publish
import java.nio.charset.StandardCharsets
import java.util.UUID

class MqttViewModel : ViewModel() {

    private var client: Mqtt5Client? = null

    // Estado de conexión
    var isConnected = mutableStateOf(false)
    var statusMessage = mutableStateOf("Desconectado")

    // Datos del sensor

    var luz = mutableStateOf("0%")

    // Configuración HiveMQ
    private val brokerHost = "345b85bec4554c6c8e0c1e15e130cd3b.s1.eu.hivemq.cloud"
    private val brokerPort = 8883

    private val username = "marina"
    private val password = "marina123"

    // Topics
    private val controlLedTopic = "control-led"
    private val sensorTopic = "sensor/luz"

    fun connectToBroker() {

        statusMessage.value = "Conectando..."

        try {

            client = Mqtt5Client.builder()
                .identifier(UUID.randomUUID().toString())
                .serverHost(brokerHost)
                .serverPort(brokerPort)
                .sslWithDefaultConfig()
                .simpleAuth()
                .username(username)
                .password(password.toByteArray())
                .applySimpleAuth()
                .build()

            client!!.toAsync().connect().whenComplete { _, throwable ->

                if (throwable != null) {

                    statusMessage.value = "Error: ${throwable.message}"
                    isConnected.value = false

                } else {

                    statusMessage.value = "Conectado a HiveMQ"
                    isConnected.value = true

                    subscribeSensor()
                }
            }

        } catch (e: Exception) {

            statusMessage.value = "Error: ${e.message}"
        }
    }

    /**
     * Recibe datos publicados por el ESP32
     * Formato esperado:
     *
     * 233,5
     *
     * ADC,Porcentaje
     */
    private fun subscribeSensor() {

        client?.toAsync()
            ?.subscribeWith()
            ?.topicFilter(sensorTopic)
            ?.callback { publish ->

                val mensaje = String(publish.payloadAsBytes)

                luz.value = "$mensaje %"

            }
            ?.send()
    }

    /**
     * Enviar comando al ESP32
     * 1 = Encender
     * 0 = Apagar
     */
    fun publishMessage(message: String) {

        if (!isConnected.value) {

            statusMessage.value = "Primero conecta a HiveMQ"

            return
        }

        client?.toAsync()
            ?.publish(
                Mqtt5Publish.builder()
                    .topic(controlLedTopic)
                    .payload(message.toByteArray())
                    .build()
            )
            ?.whenComplete { _, throwable ->

                if (throwable != null) {

                    statusMessage.value =
                        "Error al enviar: ${throwable.message}"

                } else {

                    statusMessage.value =
                        "Comando enviado correctamente"

                }
            }
    }

    override fun onCleared() {

        super.onCleared()

        try {

            client?.toAsync()?.disconnect()

        } catch (_: Exception) {
        }
    }
}