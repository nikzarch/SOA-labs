package com.truskovski.config;

import com.truskovski.service.SpecialOperationsRemote;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.jndi.JndiTemplate;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import javax.naming.NamingException;

import java.util.List;
import java.util.Locale;

@Configuration
public class AppConf {

    @Bean
    public MessageSource messageSource() {
        var messageSource = new ReloadableResourceBundleMessageSource();
        messageSource.setBasename("classpath:messages");
        messageSource.setDefaultEncoding("UTF-8");
        messageSource.setFallbackToSystemLocale(false);
        return messageSource;
    }

    @Bean
    public LocaleResolver localeResolver() {
        var resolver = new AcceptHeaderLocaleResolver();
        resolver.setSupportedLocales(List.of(Locale.forLanguageTag("ru"), Locale.ENGLISH));
        resolver.setDefaultLocale(Locale.forLanguageTag("ru"));
        return resolver;
    }

    @Bean
    public SpecialOperationsRemote specialOperationsRemote() throws NamingException {
        String name = "java:app/secondService-ejb/SpecialOperationsBean!"
                + SpecialOperationsRemote.class.getName();
        return new JndiTemplate().lookup(name, SpecialOperationsRemote.class);
    }
}
