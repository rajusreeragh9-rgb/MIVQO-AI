package com.mivqo.ai

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

data class LocalReminder(val id:String,val title:String,val hour:Int,val minute:Int)
data class MoneyEntry(val id:String,val person:String,val amount:Double,val direction:String,val dueDate:String,val paidAmount:Double=0.0) { val remaining:Double get()=(amount-paidAmount).coerceAtLeast(0.0) }
data class PersonalTask(val id:String,val title:String,val category:String,val done:Boolean=false)
data class StyleProfile(val faceShape:String="",val hairType:String="",val clothingStyle:String="",val notes:String="")

object PersonalStore {
 private const val PREFS="mivqo_personal"
 fun style(c:Context):StyleProfile { val p=c.getSharedPreferences(PREFS,0); return StyleProfile(p.getString("style_face","")?:"",p.getString("style_hair","")?:"",p.getString("style_clothes","")?:"",p.getString("style_notes","")?:"") }
 fun saveStyle(c:Context,s:StyleProfile) { c.getSharedPreferences(PREFS,0).edit().putString("style_face",s.faceShape).putString("style_hair",s.hairType).putString("style_clothes",s.clothingStyle).putString("style_notes",s.notes).apply() }
 fun tasks(c:Context):List<PersonalTask> = runCatching {
  val a=JSONArray(c.getSharedPreferences(PREFS,0).getString("tasks","[]"))
  (0 until a.length()).map { val o=a.getJSONObject(it); PersonalTask(o.getString("id"),o.getString("title"),o.optString("category","Task"),o.optBoolean("done",false)) }
 }.getOrDefault(emptyList())
 fun saveTask(c:Context,t:PersonalTask) {
  val a=JSONArray(); (tasks(c).filterNot{it.id==t.id}+t).forEach { a.put(JSONObject().put("id",it.id).put("title",it.title).put("category",it.category).put("done",it.done)) }
  c.getSharedPreferences(PREFS,0).edit().putString("tasks",a.toString()).apply()
 }
 fun removeTask(c:Context,t:PersonalTask) {
  val a=JSONArray(); tasks(c).filterNot{it.id==t.id}.forEach { a.put(JSONObject().put("id",it.id).put("title",it.title).put("category",it.category).put("done",it.done)) }
  c.getSharedPreferences(PREFS,0).edit().putString("tasks",a.toString()).apply()
 }
 fun reminders(c:Context):List<LocalReminder> = runCatching {
  val a=JSONArray(c.getSharedPreferences(PREFS,0).getString("reminders","[]"))
  (0 until a.length()).map { val o=a.getJSONObject(it); LocalReminder(o.getString("id"),o.getString("title"),o.getInt("hour"),o.getInt("minute")) }
 }.getOrDefault(emptyList())
 fun saveReminder(c:Context,r:LocalReminder) {
  val all=reminders(c).filterNot{it.id==r.id}+r; val a=JSONArray()
  all.forEach { a.put(JSONObject().put("id",it.id).put("title",it.title).put("hour",it.hour).put("minute",it.minute)) }
  c.getSharedPreferences(PREFS,0).edit().putString("reminders",a.toString()).apply(); ReminderScheduler.schedule(c,r)
 }
 fun removeReminder(c:Context,r:LocalReminder) {
  ReminderScheduler.cancel(c,r.id); val a=JSONArray()
  reminders(c).filterNot{it.id==r.id}.forEach { a.put(JSONObject().put("id",it.id).put("title",it.title).put("hour",it.hour).put("minute",it.minute)) }
  c.getSharedPreferences(PREFS,0).edit().putString("reminders",a.toString()).apply()
 }
 fun money(c:Context):List<MoneyEntry> = runCatching {
  val a=JSONArray(c.getSharedPreferences(PREFS,0).getString("money","[]"))
  (0 until a.length()).map { val o=a.getJSONObject(it); MoneyEntry(o.getString("id"),o.getString("person"),o.getDouble("amount"),o.getString("direction"),o.optString("dueDate",""),o.optDouble("paidAmount",0.0)) }
 }.getOrDefault(emptyList())
 fun saveMoney(c:Context,m:MoneyEntry) {
  val a=JSONArray(); (money(c)+m).forEach { a.put(JSONObject().put("id",it.id).put("person",it.person).put("amount",it.amount).put("direction",it.direction).put("dueDate",it.dueDate).put("paidAmount",it.paidAmount)) }
  c.getSharedPreferences(PREFS,0).edit().putString("money",a.toString()).apply()
 }
 fun updateMoney(c:Context,m:MoneyEntry) {
  val a=JSONArray(); (money(c).filterNot{it.id==m.id}+m).forEach { a.put(JSONObject().put("id",it.id).put("person",it.person).put("amount",it.amount).put("direction",it.direction).put("dueDate",it.dueDate).put("paidAmount",it.paidAmount)) }
  c.getSharedPreferences(PREFS,0).edit().putString("money",a.toString()).apply()
 }
 fun removeMoney(c:Context,m:MoneyEntry) {
  val a=JSONArray(); money(c).filterNot{it.id==m.id}.forEach { a.put(JSONObject().put("id",it.id).put("person",it.person).put("amount",it.amount).put("direction",it.direction).put("dueDate",it.dueDate).put("paidAmount",it.paidAmount)) }
  c.getSharedPreferences(PREFS,0).edit().putString("money",a.toString()).apply()
 }
}

object ReminderScheduler {
 fun schedule(c:Context,r:LocalReminder) {
  val am=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
  val i=android.content.Intent(c,ReminderReceiver::class.java).putExtra("id",r.id).putExtra("title",r.title).putExtra("hour",r.hour).putExtra("minute",r.minute)
  val pi=android.app.PendingIntent.getBroadcast(c,r.id.hashCode(),i,android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
  val next=Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY,r.hour);set(Calendar.MINUTE,r.minute);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0);if(timeInMillis<=System.currentTimeMillis())add(Calendar.DAY_OF_YEAR,1) }
  if(Build.VERSION.SDK_INT>=31 && am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.timeInMillis,pi)
  else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.timeInMillis,pi)
 }
 fun cancel(c:Context,id:String) {
  val i=android.content.Intent(c,ReminderReceiver::class.java)
  val pi=android.app.PendingIntent.getBroadcast(c,id.hashCode(),i,android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE)
  if(pi!=null)(c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi)
 }
 fun rescheduleAll(c:Context)=remindersSafe(c).forEach{schedule(c,it)}
 private fun remindersSafe(c:Context)=PersonalStore.reminders(c)
}

class PersonalManagerActivity:ComponentActivity() {
 private val ask=registerForActivityResult(ActivityResultContracts.RequestPermission()){}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
  if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
  setContent { PersonalManagerScreen(this) }
 }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonalManagerScreen(c:Context) {
 var tab by remember { mutableIntStateOf(0) }
 var tasks by remember { mutableStateOf(PersonalStore.tasks(c)) }
 var taskTitle by remember { mutableStateOf("") }
 var taskCategory by remember { mutableStateOf("Task") }
 var reminders by remember { mutableStateOf(PersonalStore.reminders(c)) }
 var money by remember { mutableStateOf(PersonalStore.money(c)) }
 var faceShape by remember { mutableStateOf(PersonalStore.style(c).faceShape) }
 var hairType by remember { mutableStateOf(PersonalStore.style(c).hairType) }
 var clothingStyle by remember { mutableStateOf(PersonalStore.style(c).clothingStyle) }
 var styleNotes by remember { mutableStateOf(PersonalStore.style(c).notes) }
 var styleSaved by remember { mutableStateOf(false) }
 var repayTarget by remember { mutableStateOf<MoneyEntry?>(null) }
 var repayAmount by remember { mutableStateOf("") }
 var title by remember { mutableStateOf("") }; var time by remember { mutableStateOf("08:00") }
 var person by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }
 var direction by remember { mutableStateOf("എനിക്ക് കിട്ടാനുള്ളത്") }; var due by remember { mutableStateOf("") }
 val fmt=remember { NumberFormat.getCurrencyInstance(Locale("en","IN")) }
 MaterialTheme(colorScheme=darkColorScheme()) {
  Scaffold(topBar={TopAppBar(title={Text("MIVQO Personal Manager")},navigationIcon={TextButton(onClick={ (c as? ComponentActivity)?.finish() }){Text("Back")} })}) { pad ->
   Column(Modifier.fillMaxSize().padding(pad).padding(14.dp)) {
    ScrollableTabRow(selectedTabIndex=tab) {
     Tab(tab==0,{tab=0},text={Text("Reminders")})
     Tab(tab==1,{tab=1},text={Text("Money")})
     Tab(tab==2,{tab=2},text={Text("Tasks / Plans")})
     Tab(tab==3,{tab=3},text={Text("Style")})
    }
    Spacer(Modifier.height(12.dp))
    if(tab==0) {
     Text("ദിവസേന ഓർമ്മിപ്പിക്കേണ്ട കാര്യം",style=MaterialTheme.typography.titleMedium)
     OutlinedTextField(title,{title=it},label={Text("എന്താണ് ചെയ്യേണ്ടത്?")},modifier=Modifier.fillMaxWidth())
     OutlinedTextField(time,{time=it},label={Text("സമയം (HH:mm)")},modifier=Modifier.fillMaxWidth())
     Button(onClick={
      val p=time.split(":"); val h=p.getOrNull(0)?.toIntOrNull();val m=p.getOrNull(1)?.toIntOrNull()
      if(title.isNotBlank()&&h!=null&&m!=null&&h in 0..23&&m in 0..59){PersonalStore.saveReminder(c,LocalReminder(UUID.randomUUID().toString(),title.trim(),h,m));reminders=PersonalStore.reminders(c);title=""}
     },enabled=title.isNotBlank()){Text("Daily Reminder ചേർക്കുക")}
     Spacer(Modifier.height(12.dp)); Text("നിന്റെ Reminders",style=MaterialTheme.typography.titleMedium)
     LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(reminders,key={it.id}){r->
      Card(Modifier.fillMaxWidth()){Row(Modifier.fillMaxWidth().padding(10.dp),horizontalArrangement=Arrangement.SpaceBetween){
       Column(Modifier.weight(1f)){Text(r.title);Text("%02d:%02d ദിവസേന".format(r.hour,r.minute),style=MaterialTheme.typography.bodySmall)}
       TextButton(onClick={PersonalStore.removeReminder(c,r);reminders=PersonalStore.reminders(c)}){Text("നീക്കുക")}
      }}
     }}
    } else if(tab==1) {
     Text("ആർക്കാണ് കൊടുക്കാനുള്ളത് / ആരാണ് തരാനുള്ളത്?",style=MaterialTheme.typography.titleMedium)
     OutlinedTextField(person,{person=it},label={Text("വ്യക്തിയുടെ പേര്")},modifier=Modifier.fillMaxWidth())
     OutlinedTextField(amount,{amount=it},label={Text("തുക (₹)")},modifier=Modifier.fillMaxWidth())
     Column {
      Row { FilterChip(direction=="എനിക്ക് കിട്ടാനുള്ളത്",{direction="എനിക്ക് കിട്ടാനുള്ളത്"},label={Text("എനിക്ക് കിട്ടാനുള്ളത്")});Spacer(Modifier.width(8.dp));FilterChip(direction=="ഞാൻ കൊടുക്കാനുള്ളത്",{direction="ഞാൻ കൊടുക്കാനുള്ളത്"},label={Text("ഞാൻ കൊടുക്കാനുള്ളത്")}) }
      Row { FilterChip(direction=="വരുമാനം",{direction="വരുമാനം"},label={Text("വരുമാനം")});Spacer(Modifier.width(8.dp));FilterChip(direction=="ചെലവ്",{direction="ചെലവ്"},label={Text("ചെലവ്")}) }
     }
     OutlinedTextField(due,{due=it},label={Text("തിരിച്ചടവ് തീയതി (ഐച്ഛികം)")},modifier=Modifier.fillMaxWidth())
     Button(onClick={val v=amount.toDoubleOrNull();if(person.isNotBlank()&&v!=null&&v>0){PersonalStore.saveMoney(c,MoneyEntry(UUID.randomUUID().toString(),person.trim(),v,direction,due.trim()));money=PersonalStore.money(c);person="";amount="";due=""}},enabled=person.isNotBlank()&&(amount.toDoubleOrNull()?:0.0)>0){Text("പണം ചേർക്കുക")}
     Spacer(Modifier.height(10.dp))
     Text("കിട്ടാനുള്ളത്: "+fmt.format(money.filter{it.direction=="എനിക്ക് കിട്ടാനുള്ളത്"}.sumOf{it.amount})+"  |  കൊടുക്കാനുള്ളത്: "+fmt.format(money.filter{it.direction=="ഞാൻ കൊടുക്കാനുള്ളത്"}.sumOf{it.amount}),style=MaterialTheme.typography.titleSmall)
     val incomeTotal = money.filter{it.direction=="വരുമാനം"}.sumOf{it.amount}
     val expenseTotal = money.filter{it.direction=="ചെലവ്"}.sumOf{it.amount}
     Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
      Text("സേവിങ്സ് കണക്ക്",style=MaterialTheme.typography.titleMedium)
      Text("രേഖപ്പെടുത്തിയ വരുമാനം: "+fmt.format(incomeTotal))
      Text("രേഖപ്പെടുത്തിയ ചെലവ്: "+fmt.format(expenseTotal))
      Text("ബാക്കി: "+fmt.format(incomeTotal-expenseTotal),style=MaterialTheme.typography.titleLarge)
      Text("വരുമാനവും ചെലവും ചേർക്കുന്നതനുസരിച്ചുള്ള കണക്കാണ്; ബാങ്ക് ബാലൻസ് സ്വയം ലഭിക്കുന്നതല്ല.",style=MaterialTheme.typography.bodySmall)
     } }
     LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(money,key={it.id}){m->
      Card(Modifier.fillMaxWidth()){Column(Modifier.fillMaxWidth().padding(10.dp)){
       Text(m.person,style=MaterialTheme.typography.titleSmall)
       Text(m.direction+" · ആകെ "+fmt.format(m.amount),style=MaterialTheme.typography.bodySmall)
       if(m.direction=="എനിക്ക് കിട്ടാനുള്ളത്" || m.direction=="ഞാൻ കൊടുക്കാനുള്ളത്") {
        Text("തിരിച്ചടച്ചത്: "+fmt.format(m.paidAmount)+" · ബാക്കി: "+fmt.format(m.remaining),style=MaterialTheme.typography.bodySmall)
        if(m.remaining>0) TextButton(onClick={repayTarget=m;repayAmount=""}){Text("തിരിച്ചടവ് രേഖപ്പെടുത്തുക")}
       }
       if(m.dueDate.isNotBlank()) Text("തീയതി: "+m.dueDate,style=MaterialTheme.typography.bodySmall)
       TextButton(onClick={PersonalStore.removeMoney(c,m);money=PersonalStore.money(c)}){Text("റെക്കോർഡ് നീക്കുക")}
      }}
     }}
    } else if(tab==2) {
     Text("ദിവസത്തെ Tasks / Plans",style=MaterialTheme.typography.titleMedium)
     OutlinedTextField(taskTitle,{taskTitle=it},label={Text("എന്താണ് ചെയ്യേണ്ടത്?")},modifier=Modifier.fillMaxWidth())
     Row {
      FilterChip(taskCategory=="Task",{taskCategory="Task"},label={Text("Task")})
      Spacer(Modifier.width(8.dp))
      FilterChip(taskCategory=="Plan",{taskCategory="Plan"},label={Text("Plan")})
      Spacer(Modifier.width(8.dp))
      FilterChip(taskCategory=="Habit",{taskCategory="Habit"},label={Text("Habit")})
     }
     Button(onClick={
      if(taskTitle.isNotBlank()){PersonalStore.saveTask(c,PersonalTask(UUID.randomUUID().toString(),taskTitle.trim(),taskCategory));tasks=PersonalStore.tasks(c);taskTitle=""}
     },enabled=taskTitle.isNotBlank()){Text("Save Task / Plan")}
     Spacer(Modifier.height(10.dp))
     Text("Saved items",style=MaterialTheme.typography.titleMedium)
     LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(tasks,key={it.id}){t->
      Card(Modifier.fillMaxWidth()){Row(Modifier.fillMaxWidth().padding(10.dp),horizontalArrangement=Arrangement.SpaceBetween){
       Column(Modifier.weight(1f)){Text(t.title);Text(t.category+" · "+if(t.done) "പൂർത്തിയായി" else "ബാക്കി",style=MaterialTheme.typography.bodySmall)}
       Checkbox(checked=t.done,onCheckedChange={done->PersonalStore.saveTask(c,t.copy(done=done));tasks=PersonalStore.tasks(c)})
       TextButton(onClick={PersonalStore.removeTask(c,t);tasks=PersonalStore.tasks(c)}){Text("നീക്കുക")}
      }}
     }}
    } else {
     Text("നിന്റെ Personal Style Profile",style=MaterialTheme.typography.titleMedium)
     Text("ഇവ ചേർത്താൽ ഡ്രസ്, ഹെയർകട്ട് നിർദേശങ്ങൾ കൂടുതൽ അനുയോജ്യമാക്കാം.",style=MaterialTheme.typography.bodySmall)
     OutlinedTextField(faceShape,{faceShape=it},label={Text("മുഖത്തിന്റെ ആകൃതി (ഉദാ: Oval / Round / അറിയില്ല)")},modifier=Modifier.fillMaxWidth())
     OutlinedTextField(hairType,{hairType=it},label={Text("മുടിയുടെ സ്വഭാവം (ഉദാ: Wavy / Curly / Straight)")},modifier=Modifier.fillMaxWidth())
     OutlinedTextField(clothingStyle,{clothingStyle=it},label={Text("ഇഷ്ടമുള്ള ഡ്രസ് സ്റ്റൈൽ (Casual / Formal / Streetwear)")},modifier=Modifier.fillMaxWidth())
     OutlinedTextField(styleNotes,{styleNotes=it},label={Text("മറ്റ് ഇഷ്ടങ്ങൾ / ബജറ്റ് / കുറിപ്പുകൾ")},modifier=Modifier.fillMaxWidth(),minLines=2)
     Button(onClick={PersonalStore.saveStyle(c,StyleProfile(faceShape.trim(),hairType.trim(),clothingStyle.trim(),styleNotes.trim()));styleSaved=true}){Text("Style Profile സേവ് ചെയ്യുക")}
     if(styleSaved) Text("നിന്റെ Style Profile ഫോണിൽ സേവ് ചെയ്തു.",color=MaterialTheme.colorScheme.primary)
     Text("ഈ വിവരങ്ങൾ ഈ ഫോണിൽ മാത്രം സൂക്ഷിക്കും.",style=MaterialTheme.typography.bodySmall)
    }
    if(repayTarget!=null) {
     AlertDialog(
      onDismissRequest={repayTarget=null},
      title={Text("തിരിച്ചടവ് രേഖപ്പെടുത്തുക")},
      text={Column { Text(repayTarget!!.person+" · ബാക്കി "+fmt.format(repayTarget!!.remaining)); OutlinedTextField(repayAmount,{repayAmount=it},label={Text("ഇപ്പോൾ അടച്ച തുക (₹)")}) }},
      confirmButton={TextButton(onClick={ val target=repayTarget; val paid=repayAmount.toDoubleOrNull(); if(target!=null && paid!=null && paid>0 && paid<=target.remaining) { PersonalStore.updateMoney(c,target.copy(paidAmount=target.paidAmount+paid)); money=PersonalStore.money(c); repayTarget=null } },enabled=(repayAmount.toDoubleOrNull()?:0.0)>0 && (repayAmount.toDoubleOrNull()?:0.0)<=(repayTarget?.remaining?:0.0)){Text("സേവ് ചെയ്യുക")}},
      dismissButton={TextButton(onClick={repayTarget=null}){Text("റദ്ദാക്കുക")}}
     )
    }
   }
  }
 }
}
