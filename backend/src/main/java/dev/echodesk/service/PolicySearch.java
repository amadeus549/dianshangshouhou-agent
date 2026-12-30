package dev.echodesk.service;

import static dev.echodesk.model.Domain.*;

import java.util.*;
import org.springframework.stereotype.Component;

@Component
class PolicySearch {

  // 汉字二元组保留词序，相邻词无需外部分词词典。首尾单字查询也可检索。
  private List<String> tokens(String text) {
    List<String> result = new ArrayList<>();
    for (String word : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
      if (word.isEmpty()) continue;
      if (word.length() == 1) result.add(word);
      for (int i = 1; i < word.length(); i++) result.add(word.substring(i - 1, i + 1));
    }
    return result;
  }

  List<Hit> search(String query, List<Policy> policies) {
    var terms = new HashSet<>(tokens(query));
    var docs = new ArrayList<List<String>>();
    var frequency = new HashMap<String, Integer>();
    for (Policy p : policies) {
      var words = tokens(p.title() + " " + p.keywords() + " " + p.keywords() + " " + p.body());
      docs.add(words);
      new HashSet<>(words).forEach(term -> frequency.merge(term, 1, Integer::sum));
    }
    double average = docs.stream().mapToInt(List::size).average().orElse(1);
    var hits = new ArrayList<Hit>();
    for (int i = 0; i < policies.size(); i++) {
      var doc = docs.get(i);
      double score = 0;
      for (String term : terms) {
        int tf = Collections.frequency(doc, term);
        if (tf == 0) continue;
        int df = frequency.get(term);
        double weight = Math.log(1 + (docs.size() - df + 0.5) / (df + 0.5));
        score += (weight * tf * 2.2) / (tf + 1.2 * (0.25 + (0.75 * doc.size()) / average));
      }
      Policy p = policies.get(i);
      if (score > 0) hits.add(new Hit(p.id(), p.title(), p.body(), Math.round(score * 100) / 100.0));
    }
    return hits.stream().sorted(Comparator.comparingDouble(Hit::score).reversed()).limit(3).toList();
  }
}
