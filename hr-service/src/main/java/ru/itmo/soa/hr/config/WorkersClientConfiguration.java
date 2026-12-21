package ru.itmo.soa.hr.config;

import java.io.InputStream;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.Arrays;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.transport.http.JdkHttpClientMessageSender;
import ru.itmo.soa.hr.exception.WorkersSoapFaultResolver;

@Configuration
public class WorkersClientConfiguration {

    @Bean
    public WebServiceTemplate workersWebServiceTemplate(
            Jaxb2Marshaller marshaller,
            WorkersSoapFaultResolver faultResolver,
            @Value("${workers.soap.url}") String url
    ) throws Exception {

        HttpClient.Builder httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER);

        configureTrustStore(httpClient);

        JdkHttpClientMessageSender sender =
                new JdkHttpClientMessageSender(httpClient.build());

        sender.setRequestTimeout(Duration.ofSeconds(15));

        WebServiceTemplate template = new WebServiceTemplate();

        template.setMarshaller(marshaller);
        template.setUnmarshaller(marshaller);
        template.setMessageSender(sender);
        template.setDefaultUri(url);
        template.setFaultMessageResolver(faultResolver);

        return template;
    }

    private static void configureTrustStore(HttpClient.Builder httpClient) throws Exception {
        String trustStorePath = System.getProperty("workers.truststore", "");
        if (trustStorePath.isBlank()) {
            return;
        }

        KeyStore trustStore = KeyStore.getInstance("PKCS12");
        char[] password = System.getProperty(
                "workers.truststore.password",
                ""
        ).toCharArray();

        try (InputStream input = Files.newInputStream(Path.of(trustStorePath))) {
            trustStore.load(input, password);
        } finally {
            Arrays.fill(password, '\0');
        }

        TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(
                TrustManagerFactory.getDefaultAlgorithm()
        );
        trustManagerFactory.init(trustStore);

        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, trustManagerFactory.getTrustManagers(), null);
        httpClient.sslContext(sslContext);
    }
}
