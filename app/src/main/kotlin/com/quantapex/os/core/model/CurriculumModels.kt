package com.quantapex.os.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class QuantTrack(val title: String, val shortTag: String) {
    TRACK_PY("Bare-Metal Python & CS", "PYTHON / CS"),
    TRACK_MATH("Quantitative Mathematics", "QUANT MATH"),
    TRACK_ML("ML & Deep Learning Scratch", "ML / DL"),
    TRACK_QUANT("Trading & Microstructure", "MICROSTRUCT")
}

@Serializable
enum class SimulatorKind(val title: String) {
    SIM_VOL_SURFACE("3D Vol Surface"),
    SIM_LOB("L2 Order Book"),
    SIM_MICROGRAD("Micrograd DAG"),
    SIM_EIGEN_3D("3D Eigen / SVD"),
    SIM_STOCHASTIC_OU("Stochastic OU"),
    SIM_CPYTHON_MEMORY("CPython Heap"),
    SIM_KELLY("Kelly Monte Carlo"),
    SIM_BAYES_MARKOV("Bayes / Markov")
}

@Serializable
data class LectureIndexItem(
    val id: String,
    val track: QuantTrack,
    val orderIndex: Int,
    val title: String,
    val institution: String,
    val instructor: String,
    val youtubeId: String,
    val tags: List<String> = emptyList(),
    val linkedSimulator: SimulatorKind = SimulatorKind.SIM_LOB,
    val summary: String
)

@Serializable
data class ConceptQuestion(
    val id: String,
    val stem: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

@Serializable
data class LectureDetailPayload(
    val id: String,
    val coreNotesMarkdown: String,
    val syllabusPoints: List<String>,
    val starterLabTitle: String,
    val starterLabPythonCode: String,
    val antigravityBuildPrompt: String,
    val conceptQuiz: List<ConceptQuestion>
)

@Serializable
data class TestPackManifestEntry(
    val moduleId: String,
    val version: Int = 1,
    val title: String,
    val category: QuantTrack,
    val difficulty: String,
    val questionCount: Int,
    val description: String,
    val isBundled: Boolean = true,
    val remoteUrl: String? = null
)

@Serializable
data class TestQuestion(
    val id: String,
    val stem: String,
    val codeSnippet: String? = null,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val antigravityFollowupPrompt: String
)

@Serializable
data class TestModulePayload(
    val moduleId: String,
    val version: Int = 1,
    val title: String,
    val category: QuantTrack,
    val difficulty: String,
    val questionCount: Int,
    val questions: List<TestQuestion>
)
