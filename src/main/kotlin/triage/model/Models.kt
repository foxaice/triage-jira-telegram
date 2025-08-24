package triage.model

data class StorySpec(
    val title: String,
    val description: String,
    val epicKey: String,
    val storyPoints: Int,
    val priority: String,
    val subtasks: List<SubtaskSpec>
)

enum class SubtaskType { ANDROID, IOS, SUB_TASK, QA_AUTO }

data class SubtaskSpec(
    val type: SubtaskType,
    val title: String,
    val assignee: String, // @username
    val developer: String?,
    val tester: String?,
    val priority: String,
    val storyPoints: Int,
    val description: String?
)
