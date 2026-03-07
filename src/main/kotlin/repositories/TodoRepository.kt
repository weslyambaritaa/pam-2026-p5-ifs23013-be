package org.delcom.repositories

import org.delcom.dao.TodoDAO
import org.delcom.entities.Todo
import org.delcom.helpers.suspendTransaction
import org.delcom.helpers.todoDAOToModel
import org.delcom.tables.TodoTable
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.like // TAMBAHAN IMPORT UNTUK ERROR "like"
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.lowerCase
import java.util.*

class TodoRepository : ITodoRepository {
    override suspend fun getAll(userId: String, search: String, page: Int, perPage: Int, filterStatus: Boolean?, filterUrgency: String?): Pair<List<Todo>, Long> = suspendTransaction {
        var query = TodoTable.userId eq UUID.fromString(userId)

        if (search.isNotBlank()) {
            query = query and (TodoTable.title.lowerCase() like "%${search.lowercase()}%")
        }
        if (filterStatus != null) {
            query = query and (TodoTable.isDone eq filterStatus)
        }
        if (!filterUrgency.isNullOrBlank()) {
            query = query and (TodoTable.urgency eq filterUrgency)
        }

        val totalCount = TodoDAO.find { query }.count()

        val todos = TodoDAO.find { query }
            .limit(perPage) // PERBAIKAN: Pisahkan limit dan offset
            .offset(((page - 1) * perPage).toLong()) // PERBAIKAN: Pisahkan limit dan offset
            .orderBy(TodoTable.createdAt to SortOrder.DESC)
            .map(::todoDAOToModel)

        Pair(todos, totalCount)
    }

    override suspend fun getStats(userId: String): Map<String, Long> = suspendTransaction {
        val total = TodoDAO.find { TodoTable.userId eq UUID.fromString(userId) }.count()
        val completed = TodoDAO.find { (TodoTable.userId eq UUID.fromString(userId)) and (TodoTable.isDone eq true) }.count()
        val incomplete = total - completed
        mapOf("total" to total, "completed" to completed, "incomplete" to incomplete)
    }

    override suspend fun getById(todoId: String): Todo? = suspendTransaction {
        TodoDAO
            .find {
                (TodoTable.id eq UUID.fromString(todoId))
            }
            .limit(1)
            .map(::todoDAOToModel)
            .firstOrNull()
    }

    override suspend fun create(todo: Todo): String = suspendTransaction {
        val todoDAO = TodoDAO.new {
            userId = UUID.fromString(todo.userId)
            title = todo.title
            description = todo.description
            cover = todo.cover
            urgency = todo.urgency
            isDone = todo.isDone
            createdAt = todo.createdAt
            updatedAt = todo.updatedAt
        }

        todoDAO.id.value.toString()
    }

    override suspend fun update(userId: String, todoId: String, newTodo: Todo): Boolean = suspendTransaction {
        val todoDAO = TodoDAO
            .find {
                (TodoTable.id eq UUID.fromString(todoId)) and
                        (TodoTable.userId eq UUID.fromString(userId))
            }
            .limit(1)
            .firstOrNull()

        if (todoDAO != null) {
            todoDAO.title = newTodo.title
            todoDAO.description = newTodo.description
            todoDAO.cover = newTodo.cover
            todoDAO.urgency = newTodo.urgency
            todoDAO.isDone = newTodo.isDone
            todoDAO.updatedAt = newTodo.updatedAt
            true
        } else {
            false
        }
    }

    override suspend fun delete(userId: String, todoId: String): Boolean = suspendTransaction {
        val rowsDeleted = TodoTable.deleteWhere {
            (TodoTable.id eq UUID.fromString(todoId)) and
                    (TodoTable.userId eq UUID.fromString(userId))
        }
        rowsDeleted >= 1
    }
}