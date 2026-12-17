package dev.parcelview.auth

import org.springframework.boot.autoconfigure.AutoConfigurationPackage
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.ComponentScan
import org.springframework.context.annotation.Configuration

@Configuration
@ComponentScan
@AutoConfigurationPackage
@EnableConfigurationProperties(AuthProperties::class)
class AuthModuleConfig
