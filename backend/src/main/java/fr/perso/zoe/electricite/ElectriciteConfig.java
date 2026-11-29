package fr.perso.zoe.electricite;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ElectriciteProperties.class)
public class ElectriciteConfig {
}
