package com.eggetteluo.oasystem.attendance.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component
import java.time.LocalTime

@Component
@ConfigurationProperties(prefix = "app.attendance")
class AttendanceProperties {

    var zoneId: String = "Asia/Singapore"

    var workStart: LocalTime = LocalTime.of(9, 0)

    var workEnd: LocalTime = LocalTime.of(18, 0)

    var lateGraceMinutes: Long = 5

}