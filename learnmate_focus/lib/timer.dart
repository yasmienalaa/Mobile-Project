import 'dart:async';
import 'package:flutter/material.dart';
import 'package:fluttertoast/fluttertoast.dart';
import 'package:shared_preferences/shared_preferences.dart';

class TimerPage extends StatefulWidget {
  final String course;
  final int studyMinutes;
  final int breakMinutes;

  const TimerPage({
    super.key,
    required this.course,
    required this.studyMinutes,
    required this.breakMinutes,
  });

  @override
  State<TimerPage> createState() => _TimerPageState();
}

class _TimerPageState extends State<TimerPage> {
  Timer? timer;
  int secondsLeft = 0;
  bool isStudy = true; 
  bool isRunning = false;
  bool isStarted = false; 

  @override
  void initState() {
    super.initState();
    secondsLeft = widget.studyMinutes * 60;
  }

  @override
  void dispose() {
    timer?.cancel(); 
    super.dispose();
  }

  void startTimer() {
    setState(() {
      isRunning = true;
      isStarted = true;
    });
    timer = Timer.periodic(const Duration(seconds: 1), (t) {
      setState(() {
        secondsLeft--;
      });
      if (secondsLeft <= 0) {
        finishPeriod();
      }
    });
  }

  void pauseTimer() {
    timer?.cancel();
    setState(() {
      isRunning = false;
    });
  }

  void resetTimer() {
    timer?.cancel();
    setState(() {
      isRunning = false;
      isStarted = false;
      secondsLeft = (isStudy ? widget.studyMinutes : widget.breakMinutes) * 60;
    });
  }

  void finishPeriod() {
    timer?.cancel();

    if (isStudy) {
      saveSession();
      Fluttertoast.showToast(msg: 'Study session finished! Take a break.');
    } else {
      Fluttertoast.showToast(msg: 'Break is over! Ready to study?');
    }

    setState(() {
      isStudy = !isStudy;
      isRunning = false;
      isStarted = false;
      secondsLeft = (isStudy ? widget.studyMinutes : widget.breakMinutes) * 60;
    });
  }

  Future<void> saveSession() async {
    final prefs = await SharedPreferences.getInstance();

    String name = widget.course.trim();
    if (name.isEmpty) name = 'General';

    int sessions = prefs.getInt('sessions') ?? 0;
    int focus = prefs.getInt('focusMinutes') ?? 0;
    await prefs.setInt('sessions', sessions + 1);
    await prefs.setInt('focusMinutes', focus + widget.studyMinutes);

    List<String> courses = prefs.getStringList('courses') ?? [];
    if (!courses.contains(name)) {
      courses.add(name);
      await prefs.setStringList('courses', courses);
    }
    int courseSessions = prefs.getInt('sessions_$name') ?? 0;
    int courseFocus = prefs.getInt('focus_$name') ?? 0;
    await prefs.setInt('sessions_$name', courseSessions + 1);
    await prefs.setInt('focus_$name', courseFocus + widget.studyMinutes);
  }

  String formatTime() {
    String minutes = (secondsLeft ~/ 60).toString().padLeft(2, '0');
    String seconds = (secondsLeft % 60).toString().padLeft(2, '0');
    return '$minutes:$seconds';
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Text(
          widget.course.isEmpty ? 'Pomodoro Timer' : widget.course,
          style: const TextStyle(fontWeight: FontWeight.bold),
        ),
        backgroundColor: Colors.lightGreen,
      ),
      body: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(
              isStudy ? 'Study Time' : 'Break Time',
              textAlign: TextAlign.center,
              style: const TextStyle(fontSize: 28, fontWeight: FontWeight.bold),
            ),
            const SizedBox(height: 16),
            Text(
              formatTime(),
              textAlign: TextAlign.center,
              style: const TextStyle(fontSize: 80, fontWeight: FontWeight.bold),
            ),
            const SizedBox(height: 32),
            Row(
              children: [
                Expanded(
                  child: ElevatedButton(
                    onPressed: isRunning
                        ? pauseTimer
                        : startTimer,
                    child: Text(isRunning
                        ? 'Pause'
                        : (isStarted ? 'Resume' : 'Start')),
                  ),
                ),
                const SizedBox(width: 16),
                Expanded(
                  child: ElevatedButton(
                    onPressed: resetTimer,
                    child: const Text('Reset'),
                  ),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}