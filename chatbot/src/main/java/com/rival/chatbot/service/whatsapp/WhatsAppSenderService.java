package com.rival.chatbot.service.whatsapp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.nio.file.Files;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Service
@SuppressWarnings({"rawtypes", "unchecked"})
public class WhatsAppSenderService {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppSenderService.class);
    private static final String META_GRAPH_API_URL = "https://graph.facebook.com/v21.0/";

    @Value("${evolution.api.url}")
    private String evolutionApiUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * Envia mensagem de texto via API Oficial da Meta (Zero Custo de RAM)
     */
    public void sendOfficialMetaTextMessage(String phoneNumberId, String accessToken, String to, String messageText) {
        String url = META_GRAPH_API_URL + phoneNumberId + "/messages";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(accessToken);

        Map textObj = new HashMap();
        textObj.put("preview_url", false);
        textObj.put("body", messageText);

        Map body = new HashMap();
        body.put("messaging_product", "whatsapp");
        body.put("recipient_type", "individual");
        body.put("to", to.replaceAll("[^0-9]", ""));
        body.put("type", "text");
        body.put("text", textObj);

        try {
            restTemplate.postForEntity(url, new HttpEntity(body, headers), String.class);
            log.info("Mensagem enviada via WhatsApp Cloud API Oficial (Meta) para {}", to);
        } catch (HttpStatusCodeException e) {
            log.error("Erro na API Oficial da Meta ({}): {}", e.getStatusCode(), e.getResponseBodyAsString());
        } catch (Exception e) {
            log.error("Falha ao enviar mensagem via Meta Cloud API: ", e);
        }
    }

    /**
     * Envia midia por URL via API Oficial da Meta (Imagem, Audio, Video, Documento)
     */
    public void sendOfficialMetaMediaFromUrl(String phoneNumberId, String accessToken, String to, String caption, String fileUrl, String mimeType) {
        String url = META_GRAPH_API_URL + phoneNumberId + "/messages";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(accessToken);

        String mediaType = "image";
        if (mimeType != null) {
            if (mimeType.startsWith("audio")) mediaType = "audio";
            else if (mimeType.startsWith("video")) mediaType = "video";
            else if (mimeType.startsWith("application")) mediaType = "document";
        }

        Map mediaObj = new HashMap();
        mediaObj.put("link", fileUrl);
        if (caption != null && !caption.isBlank() && !"audio".equals(mediaType)) {
            mediaObj.put("caption", caption);
        }

        Map body = new HashMap();
        body.put("messaging_product", "whatsapp");
        body.put("recipient_type", "individual");
        body.put("to", to.replaceAll("[^0-9]", ""));
        body.put("type", mediaType);
        body.put(mediaType, mediaObj);

        try {
            restTemplate.postForEntity(url, new HttpEntity(body, headers), String.class);
            log.info("Midia ({}) enviada via WhatsApp Cloud API Oficial (Meta) para {}", mediaType, to);
        } catch (Exception e) {
            log.error("Erro ao enviar midia via Meta Cloud API: ", e);
        }
    }

    /**
     * Envia mensagem de texto via Evolution API
     */
    public void sendMessage(String instanceName, String apiKey, String to, String messageText) {
        String url = evolutionApiUrl + "/message/sendText/" + instanceName;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("apikey", apiKey);

        Map body = new HashMap();
        body.put("number", to);
        body.put("text", messageText);
        body.put("delay", 1200);

        try {
            restTemplate.postForEntity(url, new HttpEntity(body, headers), String.class);
            log.info("Resposta de texto enviada com sucesso para {} via instancia {}", to, instanceName);
        } catch (HttpStatusCodeException e) {
            log.error("Erro da Evolution API ao enviar texto ({}): {}", e.getStatusCode(), e.getResponseBodyAsString());
        } catch (Exception e) {
            log.error("Falha de rede ao comunicar com a Evolution API: ", e);
        }
    }

    public void sendMediaMessage(String instanceName, String apiKey, String to, String caption, File file) {
        try {
            byte[] fileContent = Files.readAllBytes(file.toPath());
            String base64Media = Base64.getEncoder().encodeToString(fileContent);
            String fileName = file.getName().toLowerCase();

            if (fileName.endsWith(".webm") || fileName.endsWith(".ogg") || fileName.endsWith(".mp3") || fileName.endsWith(".wav")) {
                sendWhatsAppAudio(instanceName, apiKey, to, base64Media);
                return;
            }

            String url = evolutionApiUrl + "/message/sendMedia/" + instanceName;
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("apikey", apiKey);

            String mediaType = "document";
            String mimeType = "application/octet-stream";

            if (fileName.endsWith(".png")) { mediaType = "image"; mimeType = "image/png"; }
            else if (fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")) { mediaType = "image"; mimeType = "image/jpeg"; }
            else if (fileName.endsWith(".gif")) { mediaType = "image"; mimeType = "image/gif"; }
            else if (fileName.endsWith(".webp")) { mediaType = "image"; mimeType = "image/webp"; }
            else if (fileName.endsWith(".mp4")) { mediaType = "video"; mimeType = "video/mp4"; }
            else if (fileName.endsWith(".pdf")) { mediaType = "document"; mimeType = "application/pdf"; }

            Map body = new HashMap();
            body.put("number", to);
            body.put("mediatype", mediaType);
            body.put("mimetype", mimeType);
            body.put("caption", caption != null ? caption : "");
            body.put("media", base64Media);
            body.put("fileName", file.getName());
            body.put("delay", 1200);

            restTemplate.postForEntity(url, new HttpEntity(body, headers), String.class);
        } catch (Exception e) {
            log.error("Falha ao processar envio de midia para a Evolution API: ", e);
        }
    }

    private void sendWhatsAppAudio(String instanceName, String apiKey, String to, String base64Audio) {
        String url = evolutionApiUrl + "/message/sendWhatsAppAudio/" + instanceName;

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("apikey", apiKey);

        Map body = new HashMap();
        body.put("number", to);
        body.put("audio", base64Audio);
        body.put("delay", 1200);
        body.put("encoding", true);

        try {
            restTemplate.postForEntity(url, new HttpEntity(body, headers), String.class);
        } catch (Exception e) {
            log.error("Falha ao enviar audio para a Evolution API: ", e);
        }
    }

    public void sendMediaMessageFromUrl(String instanceName, String apiKey, String to, String caption, String fileUrl, String mimeType) {
        try {
            if (mimeType != null && mimeType.startsWith("audio")) {
                sendWhatsAppAudio(instanceName, apiKey, to, fileUrl);
                return;
            }

            String url = evolutionApiUrl + "/message/sendMedia/" + instanceName;
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("apikey", apiKey);

            String mediaType = "image";
            if (mimeType != null && mimeType.startsWith("video")) mediaType = "video";
            else if (mimeType != null && mimeType.startsWith("application")) mediaType = "document";

            Map body = new HashMap();
            body.put("number", to);
            body.put("mediatype", mediaType);
            body.put("mimetype", mimeType != null ? mimeType : "image/jpeg");
            body.put("caption", caption != null ? caption : "");
            body.put("media", fileUrl);
            body.put("fileName", "arquivo");
            body.put("delay", 1200);

            restTemplate.postForEntity(url, new HttpEntity(body, headers), String.class);
        } catch (Exception e) {
            log.error("Erro ao enviar midia do Cloudinary para a Evolution API: ", e);
        }
    }
}