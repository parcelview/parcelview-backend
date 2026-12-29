package dev.parcelview.backend

import dev.parcelview.api.ApiModuleConfig
import dev.parcelview.auth.AuthModuleConfig
import dev.parcelview.status.StatusModuleConfig
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Import

@SpringBootApplication
@Import(ApiModuleConfig::class, AuthModuleConfig::class, StatusModuleConfig::class)
class ParcelViewApplication

fun main(args: Array<String>) {
    runApplication<ParcelViewApplication>(*args)
}
