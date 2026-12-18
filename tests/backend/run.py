"""Offline service checks. No network, live database, model, shell, or cloud provider."""
import argparse
import re
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parent
parser = argparse.ArgumentParser()
parser.add_argument('--backend', type=Path, default=ROOT.parents[1] / 'backend')
src = parser.parse_args().backend.resolve() / 'src/main/java/com/jianwei/supervision'
package = 'com.jianwei.supervision'

def put(name, text):
    path = work / (name.replace('.', '/') + '.java')
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding='utf8')

def project(name, text=None):
    if text is None:
        text = (src / (name.replace('.', '/') + '.java')).read_text(encoding='utf-8')
    put(package + '.' + name, text)

def adapter(name, body):
    full = name if not name.startswith(('mapper.', 'common.', 'service.')) else package + '.' + name
    put(full, 'package ' + full.rsplit('.', 1)[0] + ';\n' + body)

def bean(path):
    content = path.read_text(encoding='utf8')
    # Generate the accessors normally provided by Lombok without loading any jars.
    content = re.sub(r'(?m)^\s*(?:import (?:lombok|jakarta|com\.baomidou).*|@.*)$', '', content)
    def accessors(match):
        field, t, n = match.group(0), *match.groups()
        upper = n[:1].upper() + n[1:]
        return field + f'\n    public {t} get{upper}() {{return {n};}}\n    public void set{upper}({t} x) {{{n}=x;}}'
    content = re.sub(r'private ([\w<>]+) (\w+)(?:\s*=\s*[^;]+)?;', accessors, content)
    project('.'.join(path.relative_to(src).with_suffix('').parts), content)

def stubs():
    adapter('org.springframework.stereotype.Service', 'public @interface Service {}')
    adapter('org.springframework.transaction.annotation.Propagation', 'public enum Propagation { REQUIRED, MANDATORY }')
    adapter('org.springframework.transaction.annotation.Transactional', '''
        @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
        public @interface Transactional {
            Class<?>[] rollbackFor() default {};
            Propagation propagation() default Propagation.REQUIRED;
        }''')
    adapter('org.springframework.transaction.support.TransactionSynchronization',
            'public interface TransactionSynchronization {void afterCommit();}')
    adapter('org.springframework.transaction.support.TransactionSynchronizationManager', '''
        public class TransactionSynchronizationManager {
            public static TransactionSynchronization queued;
            public static void registerSynchronization(TransactionSynchronization callback){queued=callback;}
        }''')
    adapter('common.PageResponse', '''
        public record PageResponse<T>(java.util.List<T> list, Long total, Long page, Long pageSize) {}''')
    adapter('service.DriverRealtimeService', '''
        public interface DriverRealtimeService {Long resolveDrivingSessionId(String id, Long userId);}''')
    adapter('com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper', '''
        import java.util.*;
        import java.util.function.*;
        public class LambdaQueryWrapper<T> {
            public Predicate<T> filter=x->true;
            public Comparator<T> order=(x,y)->0;
            public String tail="";
            public LambdaQueryWrapper<T> eq(Function<T,?> f,Object value){return eq(true,f,value);}
            public LambdaQueryWrapper<T> eq(boolean on,Function<T,?> f,Object value){
                if (on) filter=filter.and(x->Objects.equals(f.apply(x),value)); return this;
            }
            public LambdaQueryWrapper<T> in(Function<T,?> f,Collection<?> values){
                filter=filter.and(x->values.contains(f.apply(x)));return this;
            }
            public LambdaQueryWrapper<T> like(Function<T,String> f,String value){
                filter=filter.and(x->f.apply(x).contains(value));return this;
            }
            public <R extends Comparable<R>> LambdaQueryWrapper<T> orderByAsc(Function<T,R> f){
                order=Comparator.comparing(f);return this;
            }
            public <R extends Comparable<R>> LambdaQueryWrapper<T> orderByDesc(Function<T,R> f){
                order=Comparator.comparing(f).reversed();return this;
            }
            public LambdaQueryWrapper<T> last(String sql){tail=sql;return this;}
        }''')
    adapter('mapper.Memory', '''
        import java.util.*;
        import java.util.function.*;
        import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
        public class Memory<T> {
            private final Function<T,Long> key;
            private final BiConsumer<T,Long> assign;
            private final Map<Long,T> rows=new LinkedHashMap<>();
            public int updates=0;
            public String lastSql="";
            Memory(Function<T,Long> key,BiConsumer<T,Long> assign) {this.key=key;this.assign=assign;}
            public T selectById(Long id){return rows.get(id);}
            public int insert(T v) {
                if (key.apply(v)==null) assign.accept(v,700L+rows.size());
                if(rows.putIfAbsent(key.apply(v),v)!=null) throw new AssertionError("duplicate id");
                return 1;
            }
            public int updateById(T v) {if (rows.replace(key.apply(v),v)==null) throw new AssertionError("unknown row");updates++;return 1;}
            public List<T> selectList(LambdaQueryWrapper<T> q){
                lastSql=q.tail;
                return rows.values().stream().filter(q.filter).sorted(q.order).toList();
            }
            public Long selectCount(LambdaQueryWrapper<T> q){return (long)selectList(q).size();}
            public T selectOne(LambdaQueryWrapper<T> q){return selectList(q).stream().findFirst().orElse(null);}
        }''')
    for n in ['SysUser', 'DriverProfile', 'DrivingSession', 'VehicleInfo', 'ViolationAppeal', 'ViolationRecord', 'VideoSegment', 'Notification']:
        bean(src / ('entity/' + n + '.java'))
        adapter('mapper.' + n + 'Mapper', f'''import com.jianwei.supervision.entity.{n};
            public final class {n}Mapper extends Memory<{n}> {{
                public {n}Mapper() {{super({n}::getId, {n}::setId);}}
            }}''')
    for group in ['dto/violation', 'vo/violation']:
        for p in (src/group).glob('*.java'):
            bean(p)
    for dto in ('AlgorithmEventIngestRequest','NormalizedInferenceEvent'):
        bean(src / ('dto/ai/' + dto + '.java'))

with TemporaryDirectory(prefix='test-', dir=ROOT) as tmp:
    work = Path(tmp)
    stubs()
    for name in ['common.AlgorithmEventMapping', 'common.TripSafetyScoreCalculator', 'common.ConfidenceScale',
                 'common.UserContextHolder', 'service.VodRecordingService', 'service.SmsSender',
                 'service.ViolationManageService', 'service.AlgorithmEventIngestService',
                 'service.TripViolationSummary', 'service.impl.AlgorithmEventIngestServiceImpl',
                 'service.impl.ViolationManageServiceImpl']:
        project(name)
    # Omit only the network request method; keep the actual event normalization methods.
    normalize=(src/'service/impl/RealtimeMonitorServiceImpl.java').read_text(encoding='utf8')
    start=normalize.index('public List<NormalizedInferenceEvent> normalizeInferenceEvents')
    # Exercise the same post-processing as the HTTP handler with local JSON-shaped inputs.
    response_start=normalize.index('List<Map<String, Object>> violations = castViolations(')
    response_end=normalize.index('return result;',response_start)+len('return result;')
    adapter('service.impl.RealtimeMonitorServiceImpl', '''
        import java.util.*;
        import com.jianwei.supervision.common.*;
        import com.jianwei.supervision.dto.ai.*;
        public class RealtimeMonitorServiceImpl {
            Map<String, Object> localResponse(Map<String, Object> result) {
    '''+normalize[response_start:response_end]+'\n}\n'+normalize[start:])
    project('service.impl.Regression', (ROOT/'Regression.java').read_text(encoding='utf8'))
    classes=work/'classes'
    classes.mkdir()
    files=[str(p.relative_to(work)) for p in work.rglob('*.java')]
    run(['javac','--release','17','-encoding','UTF-8','-d','classes',*files],cwd=work,check=True)
    result=run(['java','-Djava.awt.headless=true','-Dfile.encoding=UTF-8','-cp','classes',
                package+'.service.impl.Regression'],cwd=work,stdout=-1,check=True)
    rows=result.stdout.decode('utf8').splitlines()
    if len(rows)<2 or any(not line.endswith('\tPASS') for line in rows[1:]):
        raise AssertionError('Incomplete regression output')
    print('\n'.join(rows))
    (ROOT/'results.tsv').write_bytes(result.stdout)
