package com.example.workflows

import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class WorkflowGraphTest {
    private val extract = Node("research", "Investigar", "Inicio", Block.SEARCH, "Tema", emptyList())
    private val writer = Node("writer", "Redactar", "Entrega", Block.MODEL, "Escribir", listOf("research"), "vendor/writer")
    @Test fun discardedModelAssignmentsFromPlanner() {
        val graph = Plan("Informe", listOf(extract, writer))
        assertEquals("", Plan.decode(graph.encode()).nodes.last().model)
        assertEquals("vendor/writer", Plan.decode(graph.encode(), trustModels = true).nodes.last().model)
    }
    @Test fun sortsAndRejectsInvalidGraphs() {
        assertEquals(listOf("research", "writer"), Plan("Informe", listOf(writer, extract)).ordered().map { it.id })
        assertThrows(IllegalStateException::class.java) {
            Plan("Ciclo", listOf(extract.copy(after = listOf("writer")), writer)).ordered()
        }
        assertThrows(IllegalArgumentException::class.java) {
            Plan("Ref", listOf(writer)).ordered()
        }
    }
    @Test fun rerunsDownstreamWithoutCallingFrozenSearch() = runTest {
        val calls = mutableListOf<String>()
        WorkflowRun().run(Plan("Informe", listOf(writer, extract)), "Solicitud",
            mapOf("research" to StepValue("Fuentes conservadas")), setOf("writer"),
            model = { node, input ->
                assertEquals("vendor/writer", node.model)
                assertEquals("Fuentes conservadas", input)
                calls.add("model")
                StepValue("Resultado", modelId = node.model)
            },
            search = { fail("La búsqueda fijada no se puede repetir"); "" },
            record = { node, output, error ->
                assertNull(error)
                assertNotNull(output)
                calls.add(node.id)
            })
        assertEquals(listOf("research", "model", "writer"), calls)
    }
    @Test fun doesNotRunModelAfterFalseCondition() = runTest {
        val condition = Node("research", "Condición", "Inicio", Block.CONDITION, "permitir", emptyList())
        WorkflowRun().run(Plan("Informe", listOf(condition, writer)), "sin coincidencia", emptyMap(), emptySet(),
            model = { _, _ -> fail("No debería llamar al modelo"); StepValue("") }, search = { "" },
            record = { _, value, _ -> assertFalse(value!!.route) })
    }
    @Test fun transformsWithRestrictedScript() {
        assertEquals("B", applyTransform("""["TRIM",{"op":"REPLACE","find":"a","with":"b"},"UPPERCASE"]""", " a "))
        assertFalse(validTransform("""[{"op":"HTTP","url":"https://example.com"}]"""))
    }
    @Test fun cancellationPreventsStartingAnotherNode() = runTest {
        val seen = mutableListOf<String>()
        val flow = Plan("Informe", listOf(extract, writer))
        val execution = launch {
            WorkflowRun().run(flow, "Solicitud", emptyMap(), emptySet(),
                model = { _, _ -> fail("No se debe iniciar otro paso"); StepValue("") },
                search = { currentCoroutineContext().cancel(); "Respuesta descartada" },
                onStep = { seen.add(it.id) },
                record = { _, _, _ -> fail("No se debe registrar un resultado cancelado") })
        }
        execution.join()
        assertEquals(listOf("research"), seen)
    }
    @Test fun rejectsSilentModelSubstitution() {
        requireExactModel("vendor/writer", "vendor/writer")
        assertThrows(IllegalArgumentException::class.java) { requireExactModel("vendor/writer", "vendor/other") }
        assertThrows(IllegalArgumentException::class.java) { requireExactModel("vendor/writer", null) }
    }
}
