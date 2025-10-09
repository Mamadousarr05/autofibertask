package com.sonatel.autofibertask.configuration;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

@Configuration
public class KafkaProducerConfig {

    @Bean
    public KafkaTemplate<String, String> kafkaTemplate() throws Exception {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "10.137.22.196:31101");
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);

        // SSL
        props.put("security.protocol", "SSL");
        props.put("ssl.keystore.location", copyResourceToTempFile("kafka/client-keystore.p12"));
        props.put("ssl.keystore.password", "Sonatel@2025");
        props.put("ssl.key.password", "Sonatel@2025");
        props.put("ssl.truststore.location", copyResourceToTempFile("kafka/kafkatruststore.jks"));
        props.put("ssl.truststore.password", "changeit");

        ProducerFactory<String, String> producerFactory = new DefaultKafkaProducerFactory<>(props);
        return new KafkaTemplate<>(producerFactory);
    }

    public static String copyResourceToTempFile(String resourcePath) throws Exception {
        ClassPathResource resource = new ClassPathResource(resourcePath);
        InputStream inputStream = resource.getInputStream();

        File tempFile = File.createTempFile(resource.getFilename(), null);
        tempFile.deleteOnExit(); // le fichier sera supprimé à la fin

        try (FileOutputStream out = new FileOutputStream(tempFile)) {
            inputStream.transferTo(out);
        }

        return tempFile.getAbsolutePath();
    }
}
