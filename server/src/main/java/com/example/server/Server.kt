
package com.example.server

import com.example.grpcdemo.*
import io.grpc.Server
import io.grpc.ServerBuilder
import io.grpc.stub.StreamObserver
import java.util.concurrent.TimeUnit

class TaskServiceImpl : TaskServiceGrpc.TaskServiceImplBase() {

    private val tasks = mutableListOf<Task>()
    private var nextId = 1

    override fun getTasks(
        request: Empty,
        responseObserver: StreamObserver<TaskList>
    ) {
        println("[gRPC] GetTasks called")

        val response = TaskList.newBuilder()
            .addAllTasks(tasks)
            .build()

        responseObserver.onNext(response)
        responseObserver.onCompleted()
    }

    override fun createTask(
        request: CreateTaskRequest,
        responseObserver: StreamObserver<Task>
    ) {
        println("[gRPC] CreateTask: ${request.title}")

        val task = Task.newBuilder()
            .setId(nextId++)
            .setTitle(request.title)
            .setCompleted(false)
            .build()

        tasks.add(task)

        responseObserver.onNext(task)
        responseObserver.onCompleted()
    }

    override fun completeTask(
        request: CompleteTaskRequest,
        responseObserver: StreamObserver<Task>
    ) {
        println("[gRPC] CompleteTask: id=${request.id}")

        val index = tasks.indexOfFirst { it.id == request.id }

        if (index == -1) {
            responseObserver.onError(
                io.grpc.Status.NOT_FOUND
                    .withDescription("Task not found")
                    .asRuntimeException()
            )
            return
        }

        val updatedTask = tasks[index].toBuilder()
            .setCompleted(true)
            .build()

        tasks[index] = updatedTask

        responseObserver.onNext(updatedTask)
        responseObserver.onCompleted()
    }
}

fun main() {
    val server: Server = ServerBuilder
        .forPort(50051)
        .addService(TaskServiceImpl())
        .build()
        .start()

    println("--------------------------------")
    println("       gRPC DEMO BACKEND")
    println("--------------------------------")
    println("Server started on port 50051")
    println("Waiting for client connections...")

    Runtime.getRuntime().addShutdownHook(Thread {
        println("Stopping gRPC server...")
        server.shutdown()
        server.awaitTermination(5, TimeUnit.SECONDS)
    })

    server.awaitTermination()
}