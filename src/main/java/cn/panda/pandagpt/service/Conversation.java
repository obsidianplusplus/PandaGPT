package cn.panda.pandagpt.service;

import cn.panda.pandagpt.ai.Message;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * 按完整问答轮次保存的对话历史，超出字符预算时从最旧的轮次开始舍弃。
 *
 * <p>线程：由服务器主线程独占，只有不可变快照会离开主线程。
 */
public final class Conversation {
    private record Round(String question, String answer, String protocol) {
        @Override
        public String toString() {
            return "Round[private]";
        }
    }

    private final ArrayDeque<Round> rounds = new ArrayDeque<>();
    private final int maxRounds;
    private Round referenceRound;

    public Conversation(int maxRounds) {
        this.maxRounds = Math.max(0, maxRounds);
    }

    public void add(String question, String answer) {
        add(question, answer, null);
    }

    public void add(String question, String answer, String protocol) {
        if (maxRounds == 0) return;
        rounds.addLast(new Round(question, answer, protocol));
        while (rounds.size() > maxRounds) {
            if (rounds.removeFirst() == referenceRound) referenceRound = null;
        }
    }

    /** 清空全部历史，玩家要求“忘掉刚才的对话”时使用。 */
    public void clear() {
        rounds.clear();
        referenceRound = null;
    }

    public List<Message> snapshot(String question, int charBudget) {
        return snapshot(question, charBudget, "");
    }

    void markCandidates() {
        referenceRound = rounds.peekLast();
    }

    List<Message> snapshot(String question, int charBudget, String candidates) {
        if (question.length() > charBudget) throw new IllegalArgumentException("Question exceeds context budget");
        ArrayDeque<Round> selected = new ArrayDeque<>();
        int used = question.length();
        boolean include = false;
        var iterator = rounds.descendingIterator();
        while (iterator.hasNext()) {
            Round r = iterator.next();
            int size = r.question.length() + r.answer.length() + (r.protocol == null ? 0 : r.protocol.length());
            if (used + size > charBudget) break;
            if (r == referenceRound && !candidates.isEmpty() && used + size + candidates.length() <= charBudget) {
                include = true;
                used += candidates.length();
            }
            selected.addFirst(r);
            used += size;
        }
        List<Message> messages = new ArrayList<>();
        for (Round r : selected) {
            messages.add(new Message("user", r.question));
            messages.add(Message.assistant(r.answer + (include && r == referenceRound ? candidates : ""), r.protocol));
        }
        messages.add(new Message("user", question));
        return List.copyOf(messages);
    }
}
