package com.example.core

import android.util.Log
import androidx.annotation.Keep
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

@Keep
data class CoopTimestamp(
  val seconds: Long = System.currentTimeMillis() / 1000L,
  val nanoseconds: Int = 0,
) {
  companion object {
    fun now(): CoopTimestamp = CoopTimestamp(seconds = System.currentTimeMillis() / 1000L, nanoseconds = 0)
  }
}

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

fun handleStorageError(exception: Throwable, operationType: OperationType, path: String?): String {
  val causes = generateSequence(exception) { it.cause }
  val rootError = causes.firstOrNull { it !is CancellationException } ?: exception
  val errorInfoJson = JSONObject().apply {
    put("error", rootError.message ?: rootError.toString())
    put("operationType", operationType.value)
    put("path", path)
  }
  val jsonString = errorInfoJson.toString()
  Log.e("CoopStorageError", "Local Storage Error: $jsonString")
  return jsonString
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String =
  handleStorageError(exception, operationType, path)

fun friendlyStorageError(exception: Throwable): String {
  val root = generateSequence(exception) { it.cause }.lastOrNull() ?: exception
  val msg = root.localizedMessage ?: exception.localizedMessage ?: "Operation failed"
  return when {
    msg.contains("UNIQUE constraint", ignoreCase = true) ->
      "A record with the same identifier already exists."
    else -> msg
  }
}

fun friendlyFirestoreError(exception: Throwable): String = friendlyStorageError(exception)
