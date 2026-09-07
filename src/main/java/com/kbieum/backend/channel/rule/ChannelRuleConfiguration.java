package com.kbieum.backend.channel.rule;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ChannelRuleProperties.class)
public class ChannelRuleConfiguration {}
