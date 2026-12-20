package com.eggetteluo.oasystem.attendance.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock
import java.time.ZoneId

@Configuration
class AttendanceTimeConfig {

    @Bean("attendanceClock")
    fun attendanceClock(
        properties: AttendanceProperties
    ): Clock {
        return Clock.system(ZoneId.of(properties.zoneId))
    }

}