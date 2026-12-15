import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'timer.dart';
import 'package:fluttertoast/fluttertoast.dart';


class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  final TextEditingController courseController = TextEditingController();
  final TextEditingController studyController =
      TextEditingController(text: '25');
  final TextEditingController breakController =
      TextEditingController(text: '5');

  int sessions = 0;
  int focusMinutes = 0;

  List<Map<String, dynamic>> courseStats = [];

  @override
  void initState() {
    super.initState();
    loadData();
  }

  Future<void> loadData() async {
    final prefs = await SharedPreferences.getInstance();

    // build the list of courses with their own numbers
    List<String> courses = prefs.getStringList('courses') ?? [];
    List<Map<String, dynamic>> temp = [];
    for (String name in courses) {
      temp.add({
        'name': name,
        'sessions': prefs.getInt('sessions_$name') ?? 0,
        'minutes': prefs.getInt('focus_$name') ?? 0,
      });
    }

    setState(() {
      sessions = prefs.getInt('sessions') ?? 0;
      focusMinutes = prefs.getInt('focusMinutes') ?? 0;
      courseStats = temp;
      courseController.text = prefs.getString('course') ?? '';
      studyController.text = (prefs.getInt('studyMin') ?? 25).toString();
      breakController.text = (prefs.getInt('breakMin') ?? 5).toString();
    });
  }

  Future<void> clearData() async {
    final prefs = await SharedPreferences.getInstance();

    List<String> courses = prefs.getStringList('courses') ?? [];
    for (String name in courses) {
      await prefs.remove('sessions_$name');
      await prefs.remove('focus_$name');
    }

    await prefs.remove('courses');
    await prefs.remove('sessions');
    await prefs.remove('focusMinutes');

    setState(() {
      sessions = 0;
      focusMinutes = 0;
      courseStats = [];
    });

    Fluttertoast.showToast(msg: 'Statistics cleared');
  }
  Future<void> startSession() async {
    int study = int.tryParse(studyController.text) ?? 25;
    int rest = int.tryParse(breakController.text) ?? 5;
    if (study < 1) study = 1;
    if (rest < 1) rest = 1;

    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('course', courseController.text);
    await prefs.setInt('studyMin', study);
    await prefs.setInt('breakMin', rest);

    if (!mounted) return;

    await Navigator.push(
      context,
      MaterialPageRoute(
        builder: (context) => TimerPage(
          course: courseController.text,
          studyMinutes: study,
          breakMinutes: rest,
        ),
      ),
    );

    loadData();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text(
          'LearnMate Focus',
          style: TextStyle(fontWeight: FontWeight.bold),
        ),
        backgroundColor: Colors.lightGreen,
      ),
      body: SingleChildScrollView(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              TextField(
                controller: courseController,
                keyboardType: TextInputType.text,
                decoration: const InputDecoration(
                  border: OutlineInputBorder(),
                  labelText: 'Course name (optional)',
                ),
              ),
              const SizedBox(height: 16),
              Row(
                children: [
                  Expanded(
                    child: TextField(
                      controller: studyController,
                      keyboardType: TextInputType.number,
                      decoration: const InputDecoration(
                        border: OutlineInputBorder(),
                        labelText: 'Study (min)',
                      ),
                    ),
                  ),
                  const SizedBox(width: 16),
                  Expanded(
                    child: TextField(
                      controller: breakController,
                      keyboardType: TextInputType.number,
                      decoration: const InputDecoration(
                        border: OutlineInputBorder(),
                        labelText: 'Break (min)',
                      ),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 16),
              ElevatedButton(
                onPressed: startSession,
                child: const Text('Start Studying'),
              ),
              const SizedBox(height: 32),

              Card(
                child: Padding(
                  padding: const EdgeInsets.all(16),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      const Text(
                        'Total Statistics',
                        style: TextStyle(
                            fontSize: 20, fontWeight: FontWeight.bold),
                      ),
                      const SizedBox(height: 8),
                      Text('Study sessions: $sessions'),
                      Text('Total focus time: $focusMinutes min'),
                    ],
                  ),
                ),
              ),
              const SizedBox(height: 16),

              const Text(
                'Courses',
                style: TextStyle(fontSize: 20, fontWeight: FontWeight.bold),
              ),
              const SizedBox(height: 8),
              if (courseStats.isEmpty)
                const Text('No sessions yet. Finish a study session first.'),
              ListView.builder(
                shrinkWrap: true,
                physics: const NeverScrollableScrollPhysics(),
                itemCount: courseStats.length,
                itemBuilder: (context, index) {
                  return Card(
                    child: ListTile(
                      title: Text(
                        courseStats[index]['name'],
                        style: const TextStyle(fontWeight: FontWeight.bold),
                      ),
                      subtitle: Text(
                        '${courseStats[index]['sessions']} sessions  |  '
                        '${courseStats[index]['minutes']} min focus',
                      ),
                      onTap: () {
                        courseController.text = courseStats[index]['name'];
                      },
                    ),
                  );
                },
              ),
                           const SizedBox(height: 16),
              ElevatedButton(
                onPressed: clearData,
                child: const Text('Clear Statistics'),
              ), 
            ],
          ),
        ),
      ),
    );
  }
}