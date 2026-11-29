
package com.example.grpcdemo.network

import com.example.grpcdemo.*
import io.grpc.okhttp.OkHttpChannelBuilder
import java.util.concurrent.TimeUnit

class GrpcTaskClient(
    host: String = "127.0.0.1",
    port: Int = 50051
) {
    private val channel = OkHttpChannelBuilder
        .forAddress(host, port)
        .usePlaintext()
        .build()

    // Stub bez stałego deadline
    private val stub = TaskServiceGrpc.newBlockingStub(channel)

    fun getTasks(): List<Task> {
        return stub
            .withDeadlineAfter(10, TimeUnit.SECONDS)
            .getTasks(Empty.getDefaultInstance())
            .tasksList
    }

    fun createTask(title: String): Task {
        val request = CreateTaskRequest.newBuilder()
            .setTitle(title)
            .build()

        return stub
            .withDeadlineAfter(10, TimeUnit.SECONDS)
            .createTask(request)
    }

    fun completeTask(id: Int): Task {
        val request = CompleteTaskRequest.newBuilder()
            .setId(id)
            .build()

        return stub
            .withDeadlineAfter(10, TimeUnit.SECONDS)
            .completeTask(request)
    }

    fun shutdown() {
        channel.shutdown()
    }
}
