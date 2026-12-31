package com.rival.chatbot.config;

import com.rival.chatbot.service.LiveChatNotifier;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;

import java.util.regex.Pattern;

/**
 * O /ws-chat não exige login: só permite escutar os avisos de UMA empresa conhecida.
 * Curingas (/topic/**) revelariam os IDs de todas, e envios de clientes iriam direto aos painéis.
 */
public class LiveChatChannelInterceptor implements ChannelInterceptor {

    private static final Pattern ALLOWED_TOPIC =
            Pattern.compile(Pattern.quote(LiveChatNotifier.TOPIC_PREFIX) + "[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        SimpMessageType type = SimpMessageHeaderAccessor.getMessageType(message.getHeaders());
        if (type == SimpMessageType.MESSAGE) {
            throw new MessagingException("Envio nao permitido");
        }
        if (type == SimpMessageType.SUBSCRIBE) {
            String destination = SimpMessageHeaderAccessor.getDestination(message.getHeaders());
            if (destination == null || !ALLOWED_TOPIC.matcher(destination).matches()) {
                throw new MessagingException("Topico nao permitido");
            }
        }
        return message;
    }
}
