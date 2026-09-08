package com.kbieum.backend.visit.organization;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@PropertySource("classpath:visit/organization/slot-generation.properties")
public class VisitOrganizationConfiguration {
}
