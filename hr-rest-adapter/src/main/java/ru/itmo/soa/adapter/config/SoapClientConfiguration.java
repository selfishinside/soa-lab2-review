package ru.itmo.soa.adapter.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.transport.http.JdkHttpClientMessageSender;
import ru.itmo.soa.adapter.exception.HrSoapFaultResolver;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class SoapClientConfiguration {

    @Bean
    public Jaxb2Marshaller soapMarshaller() {

        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();

        marshaller.setContextPaths(
                "ru.itmo.soa.contracts.common",
                "ru.itmo.soa.contracts.hr"
        );

        return marshaller;
    }

    @Bean
    public JdkHttpClientMessageSender soapMessageSender() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();

        JdkHttpClientMessageSender sender = new JdkHttpClientMessageSender(httpClient);

        sender.setRequestTimeout(Duration.ofSeconds(15));

        return sender;
    }

    @Bean
    public WebServiceTemplate hrWebServiceTemplate(
            Jaxb2Marshaller marshaller,
            JdkHttpClientMessageSender sender,
            HrSoapFaultResolver faultResolver,
            @Value("${hr.soap.url}") String url
    ) {
        WebServiceTemplate template = new WebServiceTemplate();

        template.setMarshaller(marshaller);
        template.setUnmarshaller(marshaller);
        template.setMessageSender(sender);
        template.setDefaultUri(url);
        template.setFaultMessageResolver(faultResolver);

        return template;
    }
}
