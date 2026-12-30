/*
 * Copyright (c) 2026, DZWNK
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice,
 *    this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 */
package com.dzwnk.exporter;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Client-thread only. No timer thread, background game access or missed-run replay. */
final class ExportSchedule
{
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());
    private ExportFrequency frequency;
    private long due;
    private long last;
    private String account;

    void configure(String player, ExportFrequency next, long now)
    {
        if (!player.equals(account))
        {
            account = player;
            last = 0;
            frequency = null;
        }
        if (frequency != next)
        {
            frequency = next;
            due = now + next.intervalMillis;
        }
    }

    boolean due(long now)
    {
        return frequency != null && frequency.intervalMillis > 0 && now >= due;
    }

    void requested(long now)
    {
        last = now;
        due = now + frequency.intervalMillis;
    }

    String summary()
    {
        if (frequency == ExportFrequency.AUTOMATIC) return frequency.toString();
        String next = frequency == ExportFrequency.MANUAL ? "Manual only" : "Next " + TIME.format(Instant.ofEpochMilli(due));
        return last == 0 ? next : "Last run " + TIME.format(Instant.ofEpochMilli(last)) + " · " + next;
    }
}
