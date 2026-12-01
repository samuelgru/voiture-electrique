package fr.perso.zoe.renault;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RenaultProperties.class)
public class RenaultConfig {
}
