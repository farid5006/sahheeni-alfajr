package com.farid.sahheenialfajr.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.farid.sahheenialfajr.R
import com.farid.sahheenialfajr.alarm.AlarmForegroundService
import com.farid.sahheenialfajr.alarm.AlarmScheduler
import com.farid.sahheenialfajr.data.AppPreferences
import com.farid.sahheenialfajr.data.LocaleHelper
import com.farid.sahheenialfajr.databinding.ActivityAlarmChallengeBinding
import com.farid.sahheenialfajr.domain.MathProblemGenerator
import com.farid.sahheenialfajr.model.MathProblem
import com.google.android.material.button.MaterialButton

class AlarmChallengeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlarmChallengeBinding
    private lateinit var prefs: AppPreferences
    private lateinit var currentProblem: MathProblem
    private lateinit var optionButtons: List<MaterialButton>

    private var alarmLabel: String = ""
    private var prayerKey: String? = null
    private var requireMathChallenge: Boolean = true
    private var alarmInstanceId: Long = 0L
    private var totalProblems: Int = 1
    private var solvedCount: Int = 0
    private var challengeSolved: Boolean = false

    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false

    private val duckTriggeredReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AlarmForegroundService.ACTION_DUCK_TRIGGERED) {
                presentDuckFeedbackAndSpeak()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        volumeControlStream = AudioManager.STREAM_ALARM

        binding = ActivityAlarmChallengeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        EdgeToEdgeHelper.applyScrollableInsets(binding.challengeScrollView)

        prefs = AppPreferences(this)
        optionButtons = listOf(
            binding.btnOption1,
            binding.btnOption2,
            binding.btnOption3,
            binding.btnOption4
        )

        initTts()
        setupListeners()
        blockBackAlways()

        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_EXPRESSION)) {
            restoreFromSavedState(savedInstanceState)
        } else {
            applyAlarmIntent(intent)
        }

        try {
            ContextCompat.registerReceiver(
                this,
                duckTriggeredReceiver,
                IntentFilter(AlarmForegroundService.ACTION_DUCK_TRIGGERED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Exception) {
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_LABEL, alarmLabel)
        outState.putString(STATE_PRAYER_KEY, prayerKey)
        outState.putBoolean(STATE_REQUIRE_MATH, requireMathChallenge)
        outState.putLong(STATE_INSTANCE_ID, alarmInstanceId)
        outState.putInt(STATE_TOTAL_PROBLEMS, totalProblems)
        outState.putInt(STATE_SOLVED_COUNT, solvedCount)
        outState.putBoolean(STATE_CHALLENGE_SOLVED, challengeSolved)
        if (::currentProblem.isInitialized) {
            outState.putString(STATE_EXPRESSION, currentProblem.expressionText)
            outState.putString(STATE_SPOKEN, currentProblem.spokenQuestion)
            outState.putInt(STATE_ANSWER, currentProblem.correctAnswer)
            outState.putIntArray(STATE_OPTIONS, currentProblem.options.toIntArray())
        }
    }

    private fun restoreFromSavedState(state: Bundle) {
        alarmLabel = state.getString(STATE_LABEL) ?: getString(R.string.challenge_default_title)
        prayerKey = state.getString(STATE_PRAYER_KEY)
        requireMathChallenge = state.getBoolean(STATE_REQUIRE_MATH, true)
        alarmInstanceId = state.getLong(STATE_INSTANCE_ID, 0L)
        totalProblems = state.getInt(STATE_TOTAL_PROBLEMS, prefs.problemCount)
        solvedCount = state.getInt(STATE_SOLVED_COUNT, 0)
        challengeSolved = state.getBoolean(STATE_CHALLENGE_SOLVED, false)

        val expr = state.getString(STATE_EXPRESSION).orEmpty()
        val spoken = state.getString(STATE_SPOKEN).orEmpty()
        val ans = state.getInt(STATE_ANSWER, 0)
        val opts = state.getIntArray(STATE_OPTIONS)?.toList() ?: listOf(1, 2, 3, 4)
        currentProblem = MathProblem(expr, spoken, ans, opts)

        binding.tvAlarmTitle.text = alarmLabel
        if (!requireMathChallenge) {
            showNormalAlarmDecisionStage(announce = false)
        } else if (challengeSolved) {
            showSolvedDecisionStage(announce = false)
        } else {
            binding.tvChallengeProgress.visibility = View.VISIBLE
            binding.layoutChallengeStage.visibility = View.VISIBLE
            binding.layoutDecisionStage.visibility = View.GONE
            bindCurrentProblemToViews()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val incomingId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_INSTANCE_ID, 0L)
        if (incomingId != 0L && incomingId == alarmInstanceId) {
            return
        }
        applyAlarmIntent(intent)
    }

    private fun applyAlarmIntent(intent: Intent?) {
        readIntentExtras(intent)
        totalProblems = prefs.problemCount
        solvedCount = 0
        binding.tvChallengeFeedback.text = ""

        if (requireMathChallenge) {
            challengeSolved = false
            binding.tvChallengeProgress.visibility = View.VISIBLE
            binding.layoutChallengeStage.visibility = View.VISIBLE
            binding.layoutDecisionStage.visibility = View.GONE
            loadNextProblem(announceQuestion = false)
        } else {
            showNormalAlarmDecisionStage(announce = true)
        }
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun readIntentExtras(intent: Intent?) {
        alarmLabel = intent?.getStringExtra(AlarmScheduler.EXTRA_ALARM_LABEL)
            ?: getString(R.string.challenge_default_title)
        prayerKey = intent?.getStringExtra(AlarmScheduler.EXTRA_PRAYER_KEY)
        requireMathChallenge = intent?.getBooleanExtra(AlarmScheduler.EXTRA_REQUIRE_MATH, true) ?: true
        alarmInstanceId = intent?.getLongExtra(AlarmScheduler.EXTRA_ALARM_INSTANCE_ID, 0L) ?: 0L
        binding.tvAlarmTitle.text = alarmLabel
    }

    private fun initTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val locale = LocaleHelper.effectiveLocale(this)
                val res = engine.setLanguage(locale)
                ttsReady = res != TextToSpeech.LANG_MISSING_DATA &&
                    res != TextToSpeech.LANG_NOT_SUPPORTED
                engine.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
            }
        }
    }

    private fun setupListeners() {
        binding.btnDuckAndRead.setOnClickListener {
            AlarmForegroundService.sendCommand(this, AlarmForegroundService.ACTION_DUCK_AUDIO)
        }

        optionButtons.forEachIndexed { index, button ->
            button.setOnClickListener {
                val chosenValue = currentProblem.options[index]
                handleOptionChosen(chosenValue)
            }
        }

        binding.btnDismissAlarm.setOnClickListener {
            AlarmForegroundService.sendCommand(this, AlarmForegroundService.ACTION_STOP)
            finishAndRemoveTask()
        }

        binding.btnSnoozeAlarm.setOnClickListener {
            val snoozeMins = prefs.snoozeMinutes
            AlarmScheduler.scheduleSnooze(
                context = this,
                label = alarmLabel,
                prayerKey = prayerKey,
                snoozeMinutes = snoozeMins,
                requireMathChallenge = requireMathChallenge
            )
            AlarmForegroundService.sendCommand(this, AlarmForegroundService.ACTION_STOP)
            val minsText = resources.getQuantityString(R.plurals.minutes_count, snoozeMins, snoozeMins)
            Toast.makeText(
                this,
                getString(R.string.snooze_scheduled_toast, minsText),
                Toast.LENGTH_LONG
            ).show()
            finishAndRemoveTask()
        }
    }

    private fun blockBackAlways() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val msg = getString(R.string.back_blocked_notice)
                if (!challengeSolved) {
                    binding.tvChallengeFeedback.text = msg
                }
                speakOrAnnounce(msg)
            }
        })
    }

    private fun loadNextProblem(announceQuestion: Boolean) {
        currentProblem = MathProblemGenerator.generate(
            difficulty = prefs.mathDifficulty,
            isArabic = LocaleHelper.isArabic(this)
        )
        bindCurrentProblemToViews()
        if (announceQuestion) {
            speakOrAnnounce(currentProblem.spokenQuestion)
        }
    }

    private fun bindCurrentProblemToViews() {
        val stepNumber = (solvedCount + 1).coerceAtMost(totalProblems)
        binding.tvChallengeProgress.text = getString(
            R.string.challenge_progress,
            stepNumber,
            totalProblems
        )
        binding.tvMathQuestion.text = currentProblem.expressionText
        binding.tvMathQuestion.contentDescription = currentProblem.spokenQuestion

        optionButtons.forEachIndexed { index, button ->
            val value = currentProblem.options[index]
            button.text = value.toString()
            button.contentDescription = getString(R.string.option_cd, index + 1, value)
        }
    }

    private fun handleOptionChosen(chosenValue: Int) {
        if (chosenValue == currentProblem.correctAnswer) {
            solvedCount++
            if (solvedCount >= totalProblems) {
                unlockDecisionStage()
            } else {
                val feedback = getString(R.string.correct_answer_next)
                binding.tvChallengeFeedback.text = feedback
                loadNextProblem(announceQuestion = false)
                speakOrAnnounce("$feedback ${currentProblem.spokenQuestion}")
            }
        } else {
            AlarmForegroundService.sendCommand(this, AlarmForegroundService.ACTION_RESTORE_AUDIO)
            val feedback = getString(R.string.wrong_answer_feedback)
            binding.tvChallengeFeedback.text = feedback
            loadNextProblem(announceQuestion = false)
            speakOrAnnounce("$feedback ${currentProblem.spokenQuestion}")
        }
    }

    private fun unlockDecisionStage() {
        challengeSolved = true
        AlarmForegroundService.sendCommand(this, AlarmForegroundService.ACTION_PAUSE_FOR_DECISION)
        showSolvedDecisionStage(announce = true)
    }

    private fun showSolvedDecisionStage(announce: Boolean) {
        binding.layoutChallengeStage.visibility = View.GONE
        binding.layoutDecisionStage.visibility = View.VISIBLE
        binding.tvDecisionTitle.text = getString(R.string.decision_title)
        binding.tvDecisionSubtitle.text = getString(R.string.decision_subtitle)
        val minsText = resources.getQuantityString(
            R.plurals.minutes_count,
            prefs.snoozeMinutes,
            prefs.snoozeMinutes
        )
        binding.btnSnoozeAlarm.text = getString(R.string.btn_snooze_alarm, minsText)
        binding.btnDismissAlarm.post {
            binding.btnDismissAlarm.requestFocus()
            binding.btnDismissAlarm.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED)
        }
        if (announce) {
            speakOrAnnounce("${getString(R.string.decision_title)}. ${getString(R.string.decision_subtitle)}")
        }
    }

    private fun showNormalAlarmDecisionStage(announce: Boolean) {
        challengeSolved = true
        binding.tvChallengeProgress.visibility = View.GONE
        binding.layoutChallengeStage.visibility = View.GONE
        binding.layoutDecisionStage.visibility = View.VISIBLE
        binding.tvDecisionTitle.text = getString(R.string.normal_alarm_title)
        binding.tvDecisionSubtitle.text = getString(R.string.normal_alarm_subtitle)
        val minsText = resources.getQuantityString(
            R.plurals.minutes_count,
            prefs.snoozeMinutes,
            prefs.snoozeMinutes
        )
        binding.btnSnoozeAlarm.text = getString(R.string.btn_snooze_alarm, minsText)
        binding.btnDismissAlarm.post {
            binding.btnDismissAlarm.requestFocus()
            binding.btnDismissAlarm.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED)
        }
        if (announce) {
            speakOrAnnounce("$alarmLabel. ${getString(R.string.normal_alarm_subtitle)}")
        }
    }

    private fun presentDuckFeedbackAndSpeak() {
        if (requireMathChallenge && !challengeSolved) {
            val duckSeconds = prefs.duckDurationSeconds
            val secLabel = if (LocaleHelper.isArabic(this)) "$duckSeconds ثانية" else "$duckSeconds seconds"
            val notice = getString(R.string.duck_active_notice, secLabel)
            binding.tvChallengeFeedback.text = notice
            speakOrAnnounce(currentProblem.spokenQuestion)
        } else {
            speakOrAnnounce("$alarmLabel. ${getString(R.string.normal_alarm_subtitle)}")
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        ) {
            val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            if (am?.isTouchExplorationEnabled == true) {
                // Allow TalkBack/Jieshuo volume-key shortcuts while service intercepts STREAM_ALARM
                return super.dispatchKeyEvent(event)
            }
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                AlarmForegroundService.sendCommand(this, AlarmForegroundService.ACTION_DUCK_AUDIO)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun isScreenReaderActive(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        return am != null && am.isEnabled && am.isTouchExplorationEnabled
    }

    private fun speakOrAnnounce(message: String) {
        if (isScreenReaderActive()) {
            binding.root.announceForAccessibility(message)
        } else if (ttsReady) {
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "sahheeni_tts")
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(duckTriggeredReceiver)
        } catch (_: Exception) {
        }
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    companion object {
        private const val STATE_LABEL = "state_label"
        private const val STATE_PRAYER_KEY = "state_prayer_key"
        private const val STATE_REQUIRE_MATH = "state_require_math"
        private const val STATE_INSTANCE_ID = "state_instance_id"
        private const val STATE_TOTAL_PROBLEMS = "state_total_problems"
        private const val STATE_SOLVED_COUNT = "state_solved_count"
        private const val STATE_CHALLENGE_SOLVED = "state_challenge_solved"
        private const val STATE_EXPRESSION = "state_expression"
        private const val STATE_SPOKEN = "state_spoken"
        private const val STATE_ANSWER = "state_answer"
        private const val STATE_OPTIONS = "state_options"
    }
}
