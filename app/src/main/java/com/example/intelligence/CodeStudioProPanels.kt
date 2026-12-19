package com.example.intelligence

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.core.local.CodeProjectFiles
import com.example.core.local.OrbitCodeApp
import com.example.core.local.projectFiles
import com.example.core.network.AiModelDescriptor
import com.example.core.network.SecretsConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun CodeProPanel(
    app: OrbitCodeApp, state: CodeStudioUiState, run: CodeWorkflowRun?, loadModels: suspend () -> List<AiModelDescriptor>,
    onStart: (String,List<String>,List<Int>,Long) -> Unit, onRetry: () -> Unit, onReview: () -> Unit,
    onExport: (Boolean) -> Unit, onGitHub: () -> Unit
) {
    val enabled=!state.isGenerating && !state.isCommitting && app.pendingProposal==null
    var task by remember(app.id) { mutableStateOf("") }
    var models by remember(app.id) { mutableStateOf(List(3) { state.selectedModel.id }) }
    var limits by remember(app.id) { mutableStateOf(listOf("2048","8192","2048")) }
    var budget by remember(app.id) { mutableStateOf("50000") }
    var pickerRole by remember { mutableStateOf<Int?>(null) }
    var confirm by remember { mutableStateOf("") }
    var output by remember { mutableStateOf<CodeWorkflowStep?>(null) }
    val parsedLimits=limits.map { it.toIntOrNull() ?: 0 }
    val parsedBudget=budget.toLongOrNull() ?: 0
    val included = remember(app.htmlCode,app.files,state.contextFiles) {
        app.projectFiles().filterKeys { path -> path in (state.contextFiles ?: app.projectFiles().keys) && !CodeProjectFiles.isBinary(path) }
    }
    val contextEstimate=included.values.sumOf { (it.length.toLong()+2)/3 }
    val valid=enabled && task.isNotBlank() && parsedLimits.all { it in 256..32768 } &&
        parsedBudget in 1500..250000 && parsedBudget >= parsedLimits.sum() && models.all { it.isNotBlank() }
    val baseHash=remember(app.htmlCode,app.files) { CodeProjectFiles.snapshotHash(app.projectFiles()) }
    LazyColumn(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)) {
        item { Text("Distribución",style=MaterialTheme.typography.titleMedium) }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                OutlinedButton(onClick={onExport(false)},enabled=!state.isCommitting && !state.isGenerating) { Text("Exportar ZIP") }
                Spacer(Modifier.width(4.dp))
                OutlinedButton(onClick={onExport(true)},enabled=!state.isCommitting && !state.isGenerating) { Text("Exportar PWA") }
                Spacer(Modifier.width(4.dp))
                OutlinedButton(onClick=onGitHub,enabled=!state.isCommitting && !state.isGenerating) { Text("GitHub / Pages") }
            }
            Text("Se exporta el snapshot actual, sin historial, propuestas ni llaves. La PWA necesita un servidor HTTPS para instalarse.",style=MaterialTheme.typography.labelSmall)
        }
        item {
            HorizontalDivider()
            Text("Equipo de desarrollo Pro",style=MaterialTheme.typography.titleLarge)
            Text("Planificador → Programador → Revisor → comprobación → aprobación",style=MaterialTheme.typography.labelMedium)
            OutlinedTextField(task,{task=it},label={Text("Objetivo del equipo")},modifier=Modifier.fillMaxWidth(),minLines=3,maxLines=6,enabled=enabled)
        }
        items(CODE_ROLES.indices.toList()) { i ->
            Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                    Text(CODE_ROLES[i],style=MaterialTheme.typography.titleSmall)
                    TextButton(onClick={pickerRole=i},enabled=enabled) { Text(models[i]) }
                    OutlinedTextField(limits[i],{ text -> limits=limits.mapIndexed{at,old->if(at==i) text.filter{it.isDigit()}.take(5) else old} },
                        label={Text("Máximo salida (tokens)")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),enabled=enabled,modifier=Modifier.fillMaxWidth())
                }
            }
        }
        item {
            OutlinedTextField(budget,{budget=it.filter{c->c.isDigit()}.take(6)},label={Text("Presupuesto total de tokens (estimado)")},
                singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),enabled=enabled,modifier=Modifier.fillMaxWidth())
            Text("${included.size} archivos de texto · ≈ $contextEstimate tokens de contenido por llamada, más prompts, plan, parche y revisión. Historial global y llaves excluidos.",style=MaterialTheme.typography.labelSmall)
            Text("Hasta tres llamadas; salida solicitada total: ${parsedLimits.sum()}. El coste y contexto reales dependen de cada proveedor.",style=MaterialTheme.typography.labelSmall)
            Button(onClick={confirm="start"},enabled=valid,modifier=Modifier.fillMaxWidth()) { Text("Ejecutar equipo") }
            if(app.pendingProposal!=null) Text("Resuelve primero la propuesta pendiente del agente.",style=MaterialTheme.typography.labelSmall)
        }
        run?.let { current ->
            item {
                HorizontalDivider()
                Text("Última ejecución · ${current.status}",style=MaterialTheme.typography.titleMedium)
                Text("${current.used} / ${current.budget} tokens${if(current.hasEstimates) " (incluye estimaciones)" else ""}")
                Text("Coste informado/estimado por proveedor: USD ${"%.5f".format(current.knownCost)} · ${current.unknownCostCalls} llamadas sin coste disponible",style=MaterialTheme.typography.labelSmall)
                if(current.unknownUsageCalls>0) Text("${current.unknownUsageCalls} llamadas sin uso conocido; el presupuesto restante puede ser inexacto.",color=MaterialTheme.colorScheme.error)
                current.error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
                if(current.baseHash!=baseHash) Text("El proyecto cambió. Este resultado no puede aplicarse.",color=MaterialTheme.colorScheme.error)
            }
            items(current.steps) { step ->
                Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                        Text("${step.role} · ${step.status}",style=MaterialTheme.typography.titleSmall)
                        Text("Solicitado: ${step.model}",style=MaterialTheme.typography.labelSmall)
                        Text("Resuelto: ${step.resolvedModel ?: "sin identificar"}",style=MaterialTheme.typography.labelSmall)
                        step.inputEstimate?.let { Text("Entrada estimada: $it tokens",style=MaterialTheme.typography.labelSmall) }
                        step.costEstimate?.let { Text("Presupuesto orientativo: USD ${"%.5f".format(it)}",style=MaterialTheme.typography.labelSmall) }
                        step.tokens?.let { Text("Uso: $it ${if(step.estimated) "(estimado)" else "(informado)"} tokens",style=MaterialTheme.typography.labelSmall) }
                        step.error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
                        if(step.output.isNotBlank()) TextButton(onClick={output=step}) { Text("Ver resultado") }
                    }
                }
            }
            if(current.status=="ready") item {
                Text("Comprobación estática: ${current.diagnostics.size} avisos. Las pruebas de ejecución se hacen en Preview antes de aprobar.",style=MaterialTheme.typography.bodySmall)
                current.diagnostics.take(10).forEach { Text(it,style=MaterialTheme.typography.labelSmall) }
                Button(onClick=onReview,enabled=enabled&&current.baseHash==baseHash,modifier=Modifier.fillMaxWidth()) { Text("Enviar propuesta a revisión de archivos") }
            }
            if(current.status in setOf("failed","cancelled","interrupted","queued")) item {
                OutlinedButton(onClick={confirm="retry"},enabled=enabled&&current.baseHash==baseHash,modifier=Modifier.fillMaxWidth()) { Text("Reintentar desde paso pendiente") }
            }
        }
    }
    pickerRole?.let { i ->
        com.example.core.ui.OrbitModelPicker(selectedId=models[i],onSelect={ id -> models=models.mapIndexed { at,old -> if(at==i) id else old };pickerRole=null },
            loadModels=loadModels,textOnly=true,enabled=enabled,dialogOnly=true,onDismiss={pickerRole=null})
    }
    output?.let { step ->
        AlertDialog(onDismissRequest={output=null},title={Text(step.role)},text={
            LazyColumn(Modifier.heightIn(max=450.dp)) { items(step.output.lines()) { line -> Text(line,fontFamily=FontFamily.Monospace,style=MaterialTheme.typography.bodySmall) } }
        },confirmButton={TextButton(onClick={output=null}){Text("Cerrar")}})
    }
    if(confirm.isNotEmpty()) AlertDialog(onDismissRequest={confirm=""},title={Text(if(confirm=="start") "Confirmar ejecución" else "Confirmar reintento")},
        text={Text(if(confirm=="start") "Se enviará el objetivo, instrucciones y archivos seleccionados a los tres modelos elegidos, en secuencia. Presupuesto orientativo de $parsedBudget tokens. No se aplicarán cambios automáticamente."
        else "Se conservarán los pasos exitosos. Habrá llamadas adicionales; los intentos sin respuesta pueden haber consumido cuota. El presupuesto no es una garantía de facturación.")},
        confirmButton={TextButton(onClick={val action=confirm;confirm="";if(action=="start") onStart(task,models,parsedLimits,parsedBudget) else onRetry()}){Text("Confirmar")}},
        dismissButton={TextButton(onClick={confirm=""}){Text("Cancelar")}})
}

@Composable
internal fun CodeGitHubDialog(app: OrbitCodeApp?, onImport: (CodeArchiveSnapshot,String) -> Unit, onDismiss: () -> Unit) {
    val scope=rememberCoroutineScope()
    var repo by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("main") }
    var folder by remember { mutableStateOf("") }
    var newBranch by remember { mutableStateOf("orbit/proposal") }
    var message by remember { mutableStateOf("Update project from Orbit Code Studio") }
    var token by remember { mutableStateOf("") }
    var useSavedToken by remember { mutableStateOf(false) }
    val keyStatus by SecretsConfig.snapshotFlow.collectAsState()
    fun currentToken() = if (useSavedToken) SecretsConfig.githubToken.trim() else token.trim()
    val canAuthenticate = if (useSavedToken) keyStatus.githubConfigured else token.isNotBlank()
    var pr by remember { mutableStateOf(true) }
    var pages by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var imported by remember { mutableStateOf<GitImportSnapshot?>(null) }
    var plan by remember { mutableStateOf<GitPublishPlan?>(null) }
    var plannedHash by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<GitPublishResult?>(null) }
    var diff by remember { mutableStateOf<GitFileChange?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val files=app?.let { remember(it.htmlCode,it.files) { it.projectFiles() } }
    val hash=files?.let { remember(it) { CodeProjectFiles.snapshotHash(it) } }.orEmpty()
    fun reset() { plan=null;imported=null;result=null;error=null }
    fun target()=GitTarget(repo.trim(),branch.trim(),folder.trim().trimEnd('/')).checked()
    fun launch(write: Boolean=false, block: suspend () -> Unit) {
        if(busy)return
        busy=true;writing=write;error=null
        job=scope.launch {
            try {block()}
            catch(e: CancellationException){throw e}
            catch(e: Exception){error=(e.localizedMessage ?: "Operación fallida.").take(400)+(if(write) " Revisa GitHub antes de reintentar; una solicitud podría haber llegado al servidor." else "")}
            finally{busy=false;writing=false}
        }
    }
    fun close(){ if(!busy){token="";useSavedToken=false;onDismiss()} }
    AlertDialog(onDismissRequest={close()},title={Text("GitHub · Code Studio Pro")},
        text={
            Column(Modifier.fillMaxWidth().heightIn(max=510.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("Usa un token personal fine-grained limitado al repositorio. Para repos públicos puedes leer sin token. Los tokens no entran al proyecto ni a los modelos.",style=MaterialTheme.typography.labelSmall)
                if (keyStatus.githubConfigured || useSavedToken) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(useSavedToken, { useSavedToken = it; token = ""; reset() }, enabled = !busy)
                    Text("Usar token guardado en Llaves")
                }
                OutlinedTextField(repo,{repo=it;reset()},label={Text("propietario/repositorio")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(branch,{branch=it;reset()},label={Text("Rama base")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(folder,{folder=it;reset()},label={Text("Carpeta raíz (opcional)")},singleLine=true,enabled=!busy&&!pages,modifier=Modifier.fillMaxWidth())
                if (!useSavedToken) OutlinedTextField(token,{token=it;reset()},label={Text("Token temporal de GitHub")},visualTransformation=PasswordVisualTransformation(),singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                TextButton(onClick={launch{reset();imported=CodeStudioGitHub(currentToken()).importSnapshot(target())}},enabled=!busy&&repo.isNotBlank()&&branch.isNotBlank()) {Text("Leer snapshot remoto")}
                imported?.let { snapshot ->
                    Text("${snapshot.files.size} archivos compatibles · commit ${snapshot.head.take(12)}")
                    if(snapshot.skipped.isNotEmpty()){
                        Text("Omitidos (no se importan): ${snapshot.skipped.size}",style=MaterialTheme.typography.labelMedium)
                        Text(snapshot.skipped.take(10).joinToString("\n"),style=MaterialTheme.typography.labelSmall)
                        if(snapshot.skipped.size>10) Text("y ${snapshot.skipped.size-10} más",style=MaterialTheme.typography.labelSmall)
                    }
                    Button(onClick={
                        onImport(CodeArchiveSnapshot(snapshot.target.parts.last(),snapshot.files),"Importado de ${snapshot.target.repository}@${snapshot.head.take(12)}")
                        close()
                    },enabled=!busy){Text("Importar como proyecto nuevo")}
                }
                if(app!=null && files!=null){
                    HorizontalDivider()
                    Text("Enviar proyecto actual",style=MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Checkbox(pages,{pages=it; if(it)folder="";reset()},enabled=!busy)
                        Text("Publicar PWA con GitHub Pages")
                    }
                    if(pages) Text("Solo repositorio PÚBLICO sin sitio Pages existente. La rama nueva contiene exclusivamente el proyecto PWA. Su contenido será público; la activación de Pages necesita permisos adicionales.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelSmall)
                    else Text("Se crea una rama nueva con los archivos revisados. No se borran archivos remotos ni se fuerza main.",style=MaterialTheme.typography.labelSmall)
                    OutlinedTextField(newBranch,{newBranch=it;reset()},label={Text("Nombre rama nueva")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(message,{message=it.take(200)},label={Text("Mensaje de commit")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                    if(!pages)Row(verticalAlignment=Alignment.CenterVertically){Checkbox(pr,{pr=it},enabled=!busy);Text("Abrir pull request (no fusionar)")}
                    OutlinedButton(onClick={launch{
                        reset()
                        val prepared=CodeStudioGitHub(currentToken()).prepare(target(),newBranch.trim(),app.title,files,pages)
                        plan=prepared;plannedHash=hash
                    }},enabled=!busy&&canAuthenticate&&repo.isNotBlank()&&newBranch.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Preparar diff (solo lectura)")}
                    plan?.let { prepared ->
                        Text("${prepared.changes.size} cambios → ${prepared.source.target.repository}:${prepared.branch}")
                        Text("Base ${prepared.source.head.take(12)} · ${if(prepared.source.isPublic) "repositorio público" else "repositorio privado"}",style=MaterialTheme.typography.labelSmall)
                        if(!prepared.pwaPages) Text("Los archivos remotos ausentes del proyecto se conservan; las opciones de publicación no incluyen borrados.",style=MaterialTheme.typography.labelSmall)
                        prepared.changes.forEach { change ->
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Text("${change.kind} ${change.path}",modifier=Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                                TextButton(onClick={diff=change}){Text("Diff")}
                            }
                        }
                        if(plannedHash!=hash)Text("El proyecto cambió. Prepara otro diff.",color=MaterialTheme.colorScheme.error)
                        Button(onClick={confirm=true},enabled=!busy&&canAuthenticate&&plannedHash==hash&&message.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text(if(prepared.pwaPages)"Confirmar publicación pública" else "Confirmar commit")}
                    }
                }
                if(busy){LinearProgressIndicator(Modifier.fillMaxWidth());Text(if(writing)"Escribiendo en GitHub; espera la respuesta." else "Consultando GitHub…")}
                result?.let { done ->
                    Text("Rama creada: ${done.branchUrl}")
                    Text("Commit: ${done.commit}")
                    done.pullRequestUrl?.let {Text("PR: $it")}
                    done.pagesUrl?.let {Text("Pages: $it")}
                    done.warning?.let {Text(it,style=MaterialTheme.typography.labelSmall)}
                }
                error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
            }
        },confirmButton={TextButton(onClick={close()},enabled=!busy){Text("Cerrar")}},
        dismissButton={if(busy&&!writing)TextButton(onClick={job?.cancel()}){Text("Cancelar consulta")}})
    diff?.let { change ->
        val lines=remember(change){if(change.path==".nojekyll") listOf("Archivo vacío de configuración: no procesar los archivos con Jekyll.") else if(CodeProjectFiles.isBinary(change.path))listOf("Imagen: ${change.before?.let{CodeProjectFiles.bytesFor(change.path,it).size} ?:0} → ${CodeProjectFiles.bytesFor(change.path,change.after).size} bytes", "SHA-256: "+com.example.core.local.codeStudioHash(CodeProjectFiles.bytesFor(change.path,change.after))) else codeStudioDiff(change.before,change.after).lines()}
        AlertDialog(onDismissRequest={diff=null},title={Text(change.path)},text={LazyColumn(Modifier.heightIn(max=450.dp)){items(lines){line -> Text(line,fontFamily=FontFamily.Monospace,style=MaterialTheme.typography.bodySmall,modifier=Modifier.horizontalScroll(rememberScrollState()))}}},
            confirmButton={TextButton(onClick={diff=null}){Text("Cerrar")}})
    }
    if(confirm)plan?.let { prepared ->
        AlertDialog(onDismissRequest={confirm=false},title={Text(if(prepared.pwaPages)"¿Publicar estos archivos?" else "¿Crear rama y commit?")},
            text={Text("Destino: ${prepared.source.target.repository}:${prepared.branch}. ${prepared.changes.size} archivos. ${if(prepared.source.isPublic)"El contenido de la rama será público. " else ""}Verifica que no haya secretos en el diff. ${if(prepared.pwaPages)"Se solicitará activar un sitio público Pages; no se modificará un sitio existente." else if(pr)"Se intentará crear una PR sin fusionarla." else "Solo se creará la rama."}")},
            confirmButton={TextButton(enabled=!busy&&plannedHash==hash,onClick={confirm=false;launch(true){
                result=CodeStudioGitHub(currentToken()).publish(prepared,message.trim(),pr);plan=null
            }}){Text("Autorizar escritura")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancelar")}})
    }
}
