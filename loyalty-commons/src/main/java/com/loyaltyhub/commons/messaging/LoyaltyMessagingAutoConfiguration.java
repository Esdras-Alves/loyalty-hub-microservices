package com.loyaltyhub.commons.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.loyaltyhub.commons.events.LoyaltyTopology;
import org.slf4j.MDC;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Topologia base do RabbitMQ (exchange de eventos + DLX), conversão JSON dos eventos
 * e propagação do correlation id para o MDC dos consumidores.
 */
@AutoConfiguration(after = JacksonAutoConfiguration.class, before = RabbitAutoConfiguration.class)
public class LoyaltyMessagingAutoConfiguration {

    @Bean
    TopicExchange loyaltyEventsExchange() {
        return ExchangeBuilder.topicExchange(LoyaltyTopology.EVENTS_EXCHANGE).durable(true).build();
    }

    @Bean
    DirectExchange loyaltyDeadLetterExchange() {
        return ExchangeBuilder.directExchange(LoyaltyTopology.DEAD_LETTER_EXCHANGE).durable(true).build();
    }

    @Bean
    MessageConverter loyaltyMessageConverter(ObjectMapper objectMapper) {
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTrustedPackages("com.loyaltyhub.commons.events");
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }

    /**
     * Substitui a factory padrão do Spring Boot mantendo todas as propriedades
     * (retry, conversor etc.) e adicionando o correlation id no MDC de cada mensagem recebida.
     */
    @Bean(name = "rabbitListenerContainerFactory")
    SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setAfterReceivePostProcessors(message -> {
            Object correlationId = message.getMessageProperties().getHeader(CorrelationId.MESSAGE_HEADER);
            String value = correlationId != null ? correlationId.toString() : message.getMessageProperties().getMessageId();
            if (value != null) {
                MDC.put(CorrelationId.MDC_KEY, value);
            } else {
                MDC.remove(CorrelationId.MDC_KEY);
            }
            return message;
        });
        return factory;
    }
}
