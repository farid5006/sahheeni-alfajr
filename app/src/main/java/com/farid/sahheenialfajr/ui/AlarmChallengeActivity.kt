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
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.farid.sahheenialfajr.R
import com.farid.sahheenialfajr.alarm.AlarmForegroundService
import com.farid.sahheenialfajr.alarm.AlarmScheduler
import com.farid.sahheenialfajr.data.AppPreferences
import com.farid.sahheenialfajr.databinding.ActivityAlarmChallengeBinding
import com.farid.sahheenialfajr.domain.MathProblemGenerator
import com.farid.sahheenialfajr.model.MathProblem
import com.google.android.material.button.MaterialButton
import java.util.Locale

class AlarmChallengeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlarmChallengeBinding
    private lateinit var prefs: AppPreferences
    private lateinit var currentProblem: MathProblem
    private lateinit var optionButtons: List<MaterialButton>

    private var alarmLabel: String = "منبه صلاة الفجر"
    private var prayerKey: String? = null
    private var requireMathChallenge: Boolean = true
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
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        volumeControlStream = AudioManager.STREAM_ALARM

        binding = ActivityAlarmChallengeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = AppPreferences(this)
        optionButtons = listOf(
            binding.btnOption1,
            binding.btnOption2,
            binding.btnOption3,
            binding.btnOption4
        )

        initTts()
        setupListeners()
        blockBackWhileUnsolved()
        applyAlarmIntent(intent)

        ContextCompat.registerReceiver(
            this,
            duckTriggeredReceiver,
            IntentFilter(AlarmForegroundService.ACTION_DUCK_TRIGGERED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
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
            showNormalAlarmDecisionStage()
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
        binding.tvAlarmTitle.text = alarmLabel
    }

    private fun initTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val res = engine.setLanguage(Locale("ar"))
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
            triggerDuckAndRead()
        }

        val optionNames = listOf("الأول", "الثاني", "الثالث", "الرابع")
        optionButtons.forEachIndexed { index, button ->
            button.setOnClickListener {
                val chosenValue = currentProblem.options[index]
                handleOptionChosen(chosenValue)
            }
            button.tag = optionNames[index]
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
            Toast.makeText(
                this,
                "تم تأجيل المنبه لغفوة مدتها $snoozeMins دقائق.",
                Toast.LENGTH_LONG
            ).show()
            finishAndRemoveTask()
        }
    }

    private fun blockBackWhileUnsolved() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (challengeSolved) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                } else {
                    val msg = getString(R.string.back_blocked_notice)
                    binding.tvChallengeFeedback.text = msg
                    binding.tvChallengeFeedback.announceForAccessibility(msg)
                }
            }
        })
    }

    private fun loadNextProblem(announceQuestion: Boolean) {
        currentProblem = MathProblemGenerator.generate(prefs.mathDifficulty)
        val stepNumber = (solvedCount + 1).coerceAtMost(totalProblems)
        binding.tvChallengeProgress.text = getString(
            R.string.challenge_progress,
            stepNumber,
            totalProblems
        )
        binding.tvMathQuestion.text = currentProblem.expressionText
        binding.tvMathQuestion.contentDescription = currentProblem.spokenArabicQuestion

        val optionOrdinals = listOf("الأول", "الثاني", "الثالث", "الرابع")
        optionButtons.forEachIndexed { index, button ->
            val value = currentProblem.options[index]
            button.text = value.toString()
            button.contentDescription = getString(R.string.option_cd, optionOrdinals[index], value)
        }

        if (announceQuestion) {
            speakAndAnnounce(currentProblem.spokenArabicQuestion)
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
                speakAndAnnounce("$feedback ${currentProblem.spokenArabicQuestion}")
            }
        } else {
            AlarmForegroundService.sendCommand(this, AlarmForegroundService.ACTION_RESTORE_AUDIO)
            val feedback = getString(R.string.wrong_answer_feedback)
            binding.tvChallengeFeedback.text = feedback
            loadNextProblem(announceQuestion = false)
            speakAndAnnounce("$feedback ${currentProblem.spokenArabicQuestion}")
        }
    }

    private fun unlockDecisionStage() {
        challengeSolved = true
        AlarmForegroundService.sendCommand(this, AlarmForegroundService.ACTION_PAUSE_FOR_DECISION)

        binding.layoutChallengeStage.visibility = View.GONE
        binding.layoutDecisionStage.visibility = View.VISIBLE
        binding.tvDecisionTitle.text = getString(R.string.decision_title)
        binding.tvDecisionSubtitle.text = getString(R.string.decision_subtitle)
        binding.btnSnoozeAlarm.text = getString(R.string.btn_snooze_alarm, prefs.snoozeMinutes)

        val announcement = "${getString(R.string.decision_title)}. ${getString(R.string.decision_subtitle)}"
        binding.btnDismissAlarm.requestFocus()
        speakAndAnnounce(announcement)
    }

    private fun showNormalAlarmDecisionStage() {
        challengeSolved = true
        binding.tvChallengeProgress.visibility = View.GONE
        binding.layoutChallengeStage.visibility = View.GONE
        binding.layoutDecisionStage.visibility = View.VISIBLE
        binding.tvDecisionTitle.text = getString(R.string.normal_alarm_title)
        binding.tvDecisionSubtitle.text = getString(R.string.normal_alarm_subtitle)
        binding.btnSnoozeAlarm.text = getString(R.string.btn_snooze_alarm, prefs.snoozeMinutes)
        binding.btnDismissAlarm.requestFocus()
        binding.tvDecisionTitle.announceForAccessibility(
            "$alarmLabel. ${getString(R.string.normal_alarm_subtitle)}"
        )
    }

    private fun triggerDuckAndRead() {
        AlarmForegroundService.sendCommand(this, AlarmForegroundService.ACTION_DUCK_AUDIO)
        presentDuckFeedbackAndSpeak()
    }

    private fun presentDuckFeedbackAndSpeak() {
        if (requireMathChallenge && !challengeSolved) {
            val duckSeconds = prefs.duckDurationSeconds
            val notice = getString(R.string.duck_active_notice, duckSeconds)
            binding.tvChallengeFeedback.text = notice
            speakAndAnnounce(currentProblem.spokenArabicQuestion)
        } else {
            speakAndAnnounce("$alarmLabel. ${getString(R.string.normal_alarm_subtitle)}")
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        ) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                triggerDuckAndRead()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun speakAndAnnounce(message: String) {
        binding.tvMathQuestion.announceForAccessibility(message)
        if (ttsReady) {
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
}
