package com.example.passvaultcli

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    private lateinit var cli: CliEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        cli = CliEngine(applicationContext)
        val tvConsoleOutput = findViewById<TextView>(R.id.tvConsoleOutput)
        val svConsole = findViewById<ScrollView>(R.id.svConsole)
        val etCommandInput = findViewById<EditText>(R.id.etCommandInput)

        etCommandInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                val rawInput = etCommandInput.text.toString().trim()
                if (rawInput.isNotEmpty()) {
                    etCommandInput.text.clear()
                    val result = cli.execute(rawInput)
                    if (result == null) {
                        tvConsoleOutput.text = ""
                    } else {
                        tvConsoleOutput.append("$ $rawInput\n$result\n\n")
                        svConsole.post { svConsole.fullScroll(View.FOCUS_DOWN) }
                    }
                }
                true
            } else {
                false
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (::cli.isInitialized) {
            cli.lockSession()
        }
    }
}