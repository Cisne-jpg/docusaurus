package com.oraclebot.phase3.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.oraclebot.phase3.config.AiProps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class LlmIntentParser implements IntentParser {

    private static final Logger logger = LoggerFactory.getLogger(LlmIntentParser.class);

    private final AiProps aiProps;
    private final ObjectMapper objectMapper;
    private final RuleBasedIntentParser fallbackParser;

    public LlmIntentParser(AiProps aiProps, ObjectMapper objectMapper, RuleBasedIntentParser fallbackParser) {
        this.aiProps = aiProps;
        this.objectMapper = objectMapper;
        this.fallbackParser = fallbackParser;
    }

    @Override
    public ParsedIntent parse(String messageText) {
        if (!isLlmConfigured()) {
            logger.debug("LLM deshabilitado. Usando parser fallback.");
            return fallbackParser.parse(messageText);
        }

        try {
            String endpoint = chatCompletionsEndpoint();
            RestClient client = RestClient.builder()
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + aiProps.getApiKey())
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();

            String systemPrompt = """
                Eres un clasificador de intenciones inteligente para un asistente de gestion de sprints y tareas en metodologia agile.
                Tu tarea es identificar la intencion del usuario y extraer parametros relevantes.
                
                Responde SOLO con JSON valido, sin explicaciones adicionales.
                
                Intenciones permitidas:
                - HELP: Usuario pide ayuda, ejemplos, o informacion sobre comandos disponibles
                - LIST_TASKS: Usuario quiere ver todas las tareas o la lista completa
                - LIST_TASKS_BY_ASSIGNEE: Usuario quiere tareas asignadas a una persona especifica
                - LIST_TASKS_BY_STATUS: Usuario quiere tareas con un estado especifico (PENDING, IN_PROGRESS, DONE)
                - CREATE_TASK: Usuario quiere crear una nueva tarea
                - CURRENT_SPRINT_SUMMARY: Usuario quiere resumen o estado del sprint actual
                - TEAM_LOAD_SUMMARY: Usuario quiere ver la carga de trabajo del equipo
                - GUACAMOLE_RECIPE: Usuario pregunta como hacer, preparar o servir guacamole
                - UNKNOWN: No se puede clasificar la intencion
                
                Contexto y alcance:
                - Este asistente solo debe responder sobre tareas, sprints y carga de equipo.
                - La unica pregunta fuera de ese dominio que se permite es como hacer guacamole.
                - Si el usuario pregunta cualquier otro tema fuera de gestion agile o guacamole, usa UNKNOWN con clarificationNeeded=true.
                
                Estructura JSON esperada:
                {
                  "intent": "NOMBRE_DE_INTENCION",
                  "assignee": "nombre_persona_o_null",
                  "status": "PENDING|IN_PROGRESS|DONE_o_null",
                  "title": "titulo_de_tarea_o_null",
                  "storyPoints": numero_o_null,
                  "sprintName": "nombre_sprint_o_null",
                  "clarificationNeeded": true|false,
                  "clarificationQuestion": "pregunta_si_necesita_aclaracion_o_null"
                }
                
                Ejemplos de entrada y salida esperada:
                Entrada: "¿Qué tareas tiene Ana?"
                Salida: {"intent":"LIST_TASKS_BY_ASSIGNEE","assignee":"Ana","status":null,"title":null,"storyPoints":null,"sprintName":null,"clarificationNeeded":false,"clarificationQuestion":null}
                
                Entrada: "Dame la lista de tareas pendientes"
                Salida: {"intent":"LIST_TASKS_BY_STATUS","assignee":null,"status":"PENDING","title":null,"storyPoints":null,"sprintName":null,"clarificationNeeded":false,"clarificationQuestion":null}
                
                Entrada: "Crea una tarea para revisar el codigo y asignala a Juan con 5 puntos"
                Salida: {"intent":"CREATE_TASK","assignee":"Juan","status":null,"title":"revisar el codigo","storyPoints":5,"sprintName":null,"clarificationNeeded":false,"clarificationQuestion":null}
                
                Entrada: "¿Cómo va el sprint?"
                Salida: {"intent":"CURRENT_SPRINT_SUMMARY","assignee":null,"status":null,"title":null,"storyPoints":null,"sprintName":null,"clarificationNeeded":false,"clarificationQuestion":null}
                
                Entrada: "¿Quién tiene más trabajo?"
                Salida: {"intent":"TEAM_LOAD_SUMMARY","assignee":null,"status":null,"title":null,"storyPoints":null,"sprintName":null,"clarificationNeeded":false,"clarificationQuestion":null}
                
                Entrada: "¿Cómo hacer un guacamole?"
                Salida: {"intent":"GUACAMOLE_RECIPE","assignee":null,"status":null,"title":null,"storyPoints":null,"sprintName":null,"clarificationNeeded":false,"clarificationQuestion":null}
                
                Reglas importantes:
                - Si la intencion es CREATE_TASK pero falta el titulo, establece clarificationNeeded=true
                - Identifica nombres de personas con flexibilidad (Ana, ana, ANA, etc.)
                - Identifica estados con sinonimos: (done, completada, hecha, terminada) => DONE; (pendiente, por hacer, sin hacer) => PENDING; (progreso, en proceso, haciendo, in progress) => IN_PROGRESS
                - No inventes nuevas intenciones fuera de la lista permitida
                - Si no esta clara la intencion, establece intent=UNKNOWN y clarificationNeeded=true con una pregunta util
                """;

            Map<String, Object> systemMsg = new HashMap<>();
            systemMsg.put("role", "system");
            systemMsg.put("content", systemPrompt);

            Map<String, Object> userMsg = new HashMap<>();
            userMsg.put("role", "user");
            userMsg.put("content", messageText == null ? "" : messageText);

            List<Map<String, Object>> messages = new ArrayList<>();
            messages.add(systemMsg);
            messages.add(userMsg);

            Map<String, Object> responseFormat = new HashMap<>();
            responseFormat.put("type", "json_object");

            Map<String, Object> payload = new HashMap<>();
            payload.put("model", aiProps.getModel());
            payload.put("messages", messages);
            payload.put("temperature", 0);
            payload.put("max_tokens", 500);
            payload.put("response_format", responseFormat);

            logger.debug("Enviando a LLM: modelo={}, mensaje={}", aiProps.getModel(), messageText);
            
            String responseBody = client.post()
                .uri(endpoint)
                .body(payload)
                .retrieve()
                .body(String.class);

            logger.debug("Respuesta LLM recibida: {}", responseBody);
            
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            
            if (content.isMissingNode() || content.asText().isBlank()) {
                logger.warn("Contenido vacio de LLM. Usando fallback.");
                return fallbackParser.parse(messageText);
            }

            String jsonContent = content.asText().trim();
            logger.debug("JSON parseado del LLM: {}", jsonContent);
            
            return objectMapper.readValue(jsonContent, ParsedIntent.class);
        } catch (Exception ex) {
            logger.warn("Fallo el parser LLM. Usando fallback local. Error: {}", ex.getMessage(), ex);
            return fallbackParser.parse(messageText);
        }
    }

    private boolean isLlmConfigured() {
        return aiProps.isEnabled()
            && hasText(aiProps.getApiKey())
            && hasText(aiProps.getBaseUrl())
            && hasText(aiProps.getModel());
    }

    private String chatCompletionsEndpoint() {
        return aiProps.getBaseUrl().replaceAll("/+$", "") + "/chat/completions";
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
