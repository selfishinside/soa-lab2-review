package ru.itmo.soa.hr.config;

import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.ws.soap.server.endpoint.interceptor.PayloadValidatingInterceptor;
import org.springframework.ws.config.annotation.EnableWs;
import org.springframework.ws.config.annotation.WsConfigurer;
import org.springframework.ws.server.EndpointInterceptor;
import org.springframework.ws.transport.http.MessageDispatcherServlet;
import org.springframework.ws.wsdl.wsdl11.SimpleWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;

import java.util.List;

@EnableWs
@Configuration
public class SoapConfiguration implements WsConfigurer {

    @Bean
    public ServletRegistrationBean<MessageDispatcherServlet> messageDispatcherServlet(ApplicationContext applicationContext) {

        MessageDispatcherServlet servlet = new MessageDispatcherServlet();

        servlet.setApplicationContext(applicationContext);
        servlet.setTransformWsdlLocations(true);

        return new ServletRegistrationBean<>(servlet, "/ws/*");
    }

    @Bean(name = "hr-service")
    public SimpleWsdl11Definition hrWsdl() {
        return new SimpleWsdl11Definition(new ClassPathResource("wsdl/hr.wsdl"));
    }

    @Bean(name = "hr")
    public XsdSchema hrSchema() {
        return new SimpleXsdSchema(new ClassPathResource("wsdl/hr.xsd"));
    }

    @Bean(name = "common")
    public XsdSchema commonSchema() {
        return new SimpleXsdSchema(new ClassPathResource("wsdl/common.xsd"));
    }

    @Bean
    public Jaxb2Marshaller soapMarshaller() {
        Jaxb2Marshaller marshaller = new Jaxb2Marshaller();

        marshaller.setContextPaths(
                "ru.itmo.soa.contracts.common",
                "ru.itmo.soa.contracts.hr",
                "ru.itmo.soa.contracts.mule"
        );

        return marshaller;
    }

    @Bean
    public PayloadValidatingInterceptor payloadValidatingInterceptor() {
        PayloadValidatingInterceptor interceptor = new PayloadValidatingInterceptor();

        interceptor.setSchema(new ClassPathResource("wsdl/hr.xsd"));

        interceptor.setValidateRequest(true);
        interceptor.setValidateResponse(false);

        return interceptor;
    }

    @Override
    public void addInterceptors(List<EndpointInterceptor> interceptors) {
        interceptors.add(payloadValidatingInterceptor());
    }
}
