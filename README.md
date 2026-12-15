# Urban Wildlife Rescue Coordination System

A Java command line application for a wildlife rescue organisation. It records reports of injured, trapped, displaced or abandoned animals, calculates the priority of each incident and matches it with a suitable rescue team.

## Running

Open the folder in IntelliJ IDEA and run the `Main` configuration (Java 17 or newer).

From a terminal in this folder:

```
javac -d out -sourcepath src src/com/wildliferescue/Main.java
java -cp out com.wildliferescue.Main
```

## Tests

JUnit 5 unit tests are in `test/`. Run the `All Tests` configuration in IntelliJ IDEA.

## Files

- `data/teams.csv` - rescue teams
- `data/incidents.csv` - saved incidents
- `data/incoming_reports.csv` - batch of reports for menu option 9
- `reports/` - generated rescue reports
- `logs/system.log` - activity log

## Team matching

A team is suitable when it is available, handles the animal type, has the required skill and carries the required equipment. Suitable teams in the same city zone as the incident are listed first, then the least busy ones.
