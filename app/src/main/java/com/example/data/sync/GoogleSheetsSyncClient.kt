package com.example.data.sync

import com.example.data.local.SyncEventEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class SyncResponse {
    data class PushSuccess(val newRevision: Int, val syncedEventCount: Int, val message: String) : SyncResponse()
    data class PullSuccess(val payload: BackupPayload, val message: String) : SyncResponse()
    data class Error(val message: String) : SyncResponse()
}

class GoogleSheetsSyncClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun pushBackupWithEvents(
        syncUrl: String,
        token: String,
        revision: Int,
        payloadJson: String,
        pendingEvents: List<SyncEventEntity>
    ): SyncResponse = withContext(Dispatchers.IO) {
        if (syncUrl.isBlank()) {
            return@withContext SyncResponse.Error("Alamat URL Google Apps Script belum diisi.")
        }
        if (token.isBlank()) {
            return@withContext SyncResponse.Error("ALIFIA_TOKEN wajib diisi sebelum sinkronisasi.")
        }
        val parsedUrl = syncUrl.trim().toHttpUrlOrNull()
            ?: return@withContext SyncResponse.Error("Format URL sinkronisasi tidak valid.")

        runCatching {
            val envelope = JSONObject().apply {
                put("action", "push")
                put("token", token.trim())
                put("revision", revision)
                put("events", BackupJsonCodec.encodeSyncEvents(pendingEvents))
                put("data", JSONObject(payloadJson))
            }
            val body = envelope.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(parsedUrl)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext SyncResponse.Error("Server menolak permintaan (HTTP ${response.code}).")
                }
                val json = runCatching { JSONObject(raw) }.getOrNull()
                    ?: return@withContext SyncResponse.Error("Respon server bukan JSON valid. Periksa deployment Apps Script.")
                val ok = json.optBoolean("ok", true) && !json.has("error")
                if (!ok) {
                    val err = json.optString("error", json.optString("message", "Token ditolak atau revisi bentrok."))
                    return@withContext SyncResponse.Error(err)
                }
                val newRev = json.optInt("revision", revision + 1)
                val msg = json.optString(
                    "message",
                    "Tersinkron (${pendingEvents.size} event · Revisi $newRev)."
                )
                SyncResponse.PushSuccess(
                    newRevision = newRev,
                    syncedEventCount = pendingEvents.size,
                    message = msg
                )
            }
        }.getOrElse { e ->
            SyncResponse.Error("Gagal terhubung ke Apps Script: ${e.localizedMessage ?: "Koneksi terputus"}")
        }
    }

    suspend fun pullBackup(
        syncUrl: String,
        token: String
    ): SyncResponse = withContext(Dispatchers.IO) {
        if (syncUrl.isBlank()) {
            return@withContext SyncResponse.Error("Alamat URL Google Apps Script belum diisi.")
        }
        if (token.isBlank()) {
            return@withContext SyncResponse.Error("ALIFIA_TOKEN wajib diisi untuk mengambil cadangan.")
        }
        val baseUrl = syncUrl.trim().toHttpUrlOrNull()
            ?: return@withContext SyncResponse.Error("Format URL sinkronisasi tidak valid.")
        val urlWithParams = baseUrl.newBuilder()
            .addQueryParameter("action", "pull")
            .addQueryParameter("token", token.trim())
            .build()

        runCatching {
            val request = Request.Builder()
                .url(urlWithParams)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext SyncResponse.Error("Gagal mengambil data (HTTP ${response.code}).")
                }
                val json = runCatching { JSONObject(raw) }.getOrNull()
                    ?: return@withContext SyncResponse.Error("Respon server bukan JSON valid. Periksa akses deployment.")
                if (json.has("error") || (json.has("ok") && !json.optBoolean("ok", true))) {
                    val err = json.optString("error", json.optString("message", "Akses ditolak: kunci tidak valid."))
                    return@withContext SyncResponse.Error(err)
                }
                val payload = BackupJsonCodec.decodeBackup(raw)
                val count = payload.products.size + payload.transactions.size + payload.archiveEntries.size + payload.kasbonEntries.size
                SyncResponse.PullSuccess(
                    payload = payload,
                    message = "Berhasil membaca $count catatan pada revisi ${payload.revision}."
                )
            }
        }.getOrElse { e ->
            SyncResponse.Error("Gagal mengambil cadangan: ${e.localizedMessage ?: "Koneksi terputus"}")
        }
    }

    companion object {
        const val APPS_SCRIPT_TEMPLATE = """// Alifia-Apps-Script.gs — Backend Google Sheets Privat (Event Log + Snapshot)
// Simpan ALIFIA_TOKEN di Project Settings -> Script Properties

function doGet(e) {
  var token = (e && e.parameter && e.parameter.token) || '';
  var expected = PropertiesService.getScriptProperties().getProperty('ALIFIA_TOKEN');
  if (!expected || token !== expected) {
    return jsonOut({ ok: false, error: 'Akses ditolak: ALIFIA_TOKEN tidak valid.' });
  }
  var sheet = getBackupSheet();
  var raw = sheet.getRange('A2').getValue();
  var rev = Number(sheet.getRange('B2').getValue() || 1);
  var data = raw ? JSON.parse(raw) : { products: [], transactions: [], kasbonEntries: [], archiveEntries: [] };
  return jsonOut({ ok: true, revision: rev, data: data });
}

function doPost(e) {
  var body = JSON.parse(e.postData.contents || '{}');
  var expected = PropertiesService.getScriptProperties().getProperty('ALIFIA_TOKEN');
  if (!expected || body.token !== expected) {
    return jsonOut({ ok: false, error: 'Akses ditolak: ALIFIA_TOKEN tidak valid.' });
  }
  var sheet = getBackupSheet();
  var nextRev = Number(sheet.getRange('B2').getValue() || 0) + 1;
  sheet.getRange('A2').setValue(JSON.stringify(body.data || {}));
  sheet.getRange('B2').setValue(nextRev);
  sheet.getRange('C2').setValue(new Date().toISOString());

  // Append incremental outbox events to AlifiaEventLog (never overwrites history)
  var events = body.events || [];
  if (events.length > 0) {
    var logSheet = getEventLogSheet();
    var rows = events.map(function(ev) {
      return [new Date(ev.createdAtMillis || Date.now()).toISOString(), nextRev, ev.eventId, ev.entityType, ev.action, ev.summary];
    });
    logSheet.getRange(logSheet.getLastRow() + 1, 1, rows.length, 6).setValues(rows);
  }
  return jsonOut({ ok: true, revision: nextRev, message: 'Tersinkron (' + events.length + ' event, Rev ' + nextRev + ')' });
}

function getBackupSheet() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var s = ss.getSheetByName('AlifiaSync') || ss.insertSheet('AlifiaSync');
  if (!s.getRange('A1').getValue()) {
    s.getRange('A1:C1').setValues([['PayloadJSON', 'Revision', 'UpdatedAt']]);
  }
  return s;
}

function getEventLogSheet() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var s = ss.getSheetByName('AlifiaEventLog') || ss.insertSheet('AlifiaEventLog');
  if (!s.getRange('A1').getValue()) {
    s.getRange('A1:F1').setValues([['Timestamp', 'Revision', 'EventId', 'EntityType', 'Action', 'Summary']]);
  }
  return s;
}

function jsonOut(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}"""
    }
}
