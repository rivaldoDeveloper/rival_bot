package com.rival.chatbot.service;

import com.rival.chatbot.domain.LiveChatChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Avisa o painel da empresa, em tempo real, de que há novidades no Live Chat.
 *
 * O aviso não leva dados: o endpoint /ws-chat é público no gateway, por isso o painel
 * busca o conteúdo pela API autenticada. Só é enviado depois do commit, para que essa
 * busca já encontre os dados novos.
 */
@Component
public class LiveChatNotifier {

    public static final String TOPIC_PREFIX = "/topic/sessions/";

    private static final Logger log = LoggerFactory.getLogger(LiveChatNotifier.class);
    private final SimpMessageSendingOperations messaging;

    public LiveChatNotifier(SimpMessageSendingOperations messaging) {
        this.messaging = messaging;
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onLiveChatChanged(LiveChatChangedEvent event) {
        try {
            messaging.convertAndSend(TOPIC_PREFIX + event.tenantId(), "changed");
        } catch (MessagingException e) {
            // O painel continua a consultar periodicamente; o atendimento não pode falhar por isto
            log.warn("Nao foi possivel avisar o painel em tempo real: {}", e.getMessage());
        }
    }
}
