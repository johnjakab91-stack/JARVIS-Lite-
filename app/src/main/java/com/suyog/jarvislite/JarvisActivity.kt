package com.suyog.jarvislite
import androidx.activity.ComponentActivity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.*
import androidx.lifecycle.lifecycleScope
import io.aatricks.llmedge.LLMEdge
import io.aatricks.llmedge.model.ModelSpec
import io.aatricks.llmedge.text.TextModelOptions
import io.aatricks.llmedge.text.runtime.SmolLM
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class JarvisActivity : ComponentActivity() {
 private lateinit var log: TextView
 private lateinit var prompt: EditText
 private lateinit var send: Button
 private lateinit var download: Button
 private var tts: TextToSpeech? = null
 private val repo = "unsloth/Qwen3-0.6B-GGUF"
 private val filename = "Qwen3-0.6B-Q4_K_M.gguf"
 private val prefs by lazy { getSharedPreferences("jarvis_local", MODE_PRIVATE) }
 private val history = StringBuilder()
 private val edge by lazy { LLMEdge.create(this, lifecycleScope) }
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val root = LinearLayout(this).apply { orientation=1; setPadding(24,24,24,24) }
  root.addView(TextView(this).apply { text="J.A.R.V.I.S"; textSize=28f })
  root.addView(TextView(this).apply { text="LOCAL AI • NO PAID API"; textSize=12f })
  val scroll=ScrollView(this); log=TextView(this).apply { textSize=15f; setTextIsSelectable(true); text="नमस्ते! पहले मुफ्त Local AI मॉडल डाउनलोड करें। डाउनलोड के बाद AI बिना इंटरनेट भी जवाब दे सकेगा।" }; scroll.addView(log)
  root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
  download=Button(this).apply { text="मुफ्त Local AI मॉडल डाउनलोड करें"; setOnClickListener { prepareModel() } }; root.addView(download)
  prompt=EditText(this).apply { hint="JARVIS को निर्देश दें..."; minLines=2; maxLines=5 }; root.addView(prompt)
  send=Button(this).apply { text="JARVIS को भेजें"; setOnClickListener { ask() } }; root.addView(send)
  root.addView(Button(this).apply { text="आवाज़ से बोलें"; setOnClickListener { listen() } })
  root.addView(Button(this).apply { text="बातचीत साफ करें"; setOnClickListener { history.clear(); prefs.edit().remove("history").apply(); log.text="बातचीत साफ।" } })
  setContentView(root)
  tts=TextToSpeech(this) { s -> if(s==TextToSpeech.SUCCESS) tts?.language=Locale.forLanguageTag("hi-IN") }
  history.append(prefs.getString("history","").orEmpty()); if(history.isNotEmpty()) log.text=history.toString()
  if(prefs.getBoolean("model_ready",false)) download.text="Local AI मॉडल तैयार है"
 }
 private fun prepareModel() {
  download.isEnabled=false; log.text="मुफ्त मॉडल डाउनलोड हो रहा है। इंटरनेट चालू रखें..."
  lifecycleScope.launch { try {
   val file=edge.models.prefetch(ModelSpec.huggingFace(repoId=repo,filename=filename)) { p ->
    val total=p.totalBytes ?: 0L; val downloaded=p.downloadedBytes ?: 0L; val pct=if(total>0) (downloaded*100/total).toInt() else 0
    runOnUiThread { log.text="मॉडल डाउनलोड: $pct%\n${downloaded/1048576} MB / ${if(total>0) total/1048576 else "?"} MB" }
   }
   prefs.edit().putBoolean("model_ready",true).putString("model_path",file.absolutePath).apply()
   log.text="Local AI मॉडल तैयार है: ${file.name}\nअब इंटरनेट बंद करके भी बातचीत कर सकते हैं।"; download.text="Local AI मॉडल तैयार है"
  } catch(t:Throwable) { log.text="मॉडल डाउनलोड नहीं हुआ: ${t.message}"; download.isEnabled=true } }
 }
 private fun ask() {
  val q=prompt.text.toString().trim(); if(q.isEmpty()) return
  if(!prefs.getBoolean("model_ready",false)) { log.text="पहले Local AI मॉडल डाउनलोड करें।"; return }
  prompt.setText(""); send.isEnabled=false; log.append("\n\nआप: $q\nJARVIS: सोच रहा हूँ...")
  lifecycleScope.launch { try {
   val full=history.toString()+"\nUser: "+q+"\nAssistant:"
   val answer=withContext(Dispatchers.IO) { edge.text.generate(prompt=full, model=ModelSpec.localFile(prefs.getString("model_path","")!!), systemPrompt="You are JARVIS, a helpful personal AI. Reply in Hindi when user uses Hindi. Be honest; never claim an action is done unless verified. Never perform device actions without explicit user approval.", options=TextModelOptions(useVulkan=false,useFlashAttention=false,thinkingMode=SmolLM.ThinkingMode.DISABLED,reasoningBudget=0), maxTokens=512) }
   history.append("\nUser: ").append(q).append("\nJARVIS: ").append(answer); prefs.edit().putString("history",history.toString()).apply(); log.text=history.toString()
   if(answer.length<400) tts?.speak(answer,TextToSpeech.QUEUE_FLUSH,null,"jarvis")
  } catch(t:Throwable) { log.append("\nत्रुटि: ${t.message}") } finally { send.isEnabled=true } }
 }
 private fun listen() { val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_LANGUAGE,"hi-IN"); putExtra(RecognizerIntent.EXTRA_PROMPT,"बोलिए") }; try { startActivityForResult(i,21) } catch(e:Exception) { log.text="Speech Recognition सेवा उपलब्ध नहीं है।" } }
 @Deprecated("Android compatibility") override fun onActivityResult(r:Int,c:Int,d:Intent?) { super.onActivityResult(r,c,d); if(r==21 && c==RESULT_OK) { val s=d?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull(); if(!s.isNullOrBlank()) { prompt.setText(s); ask() } } }
 override fun onDestroy() { tts?.stop(); tts?.shutdown(); super.onDestroy() }
}