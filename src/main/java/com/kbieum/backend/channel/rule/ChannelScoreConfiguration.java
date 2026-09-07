package com.kbieum.backend.channel.rule;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ChannelScoreProperties.class)
public class ChannelScoreConfiguration {}
