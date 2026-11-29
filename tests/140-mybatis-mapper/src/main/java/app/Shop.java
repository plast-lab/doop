package app;
import app.dao.GoodsMapper;
import app.dao.sub.CategoryMapper;
import app.extra.TaggedMapper;
import app.extra.UntaggedMapper;
import app.other.Helper;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
public class Shop {
    @Autowired GoodsMapper goods;
    @Autowired CategoryMapper categories;
    @Autowired TaggedMapper tagged;
    @Autowired UntaggedMapper untagged;
    @Autowired Helper helper;
    Goods one;
    List<Goods> all;
    List<Category> children;
    List<Object> notes;
    @GetMapping
    public Object show() {
        one = goods.findOne(1);
        all = goods.findAll();
        GoodsExample example = new GoodsExample();
        example.or().andNameEqualTo("x");
        goods.selectByExampleSelective(example, Goods.Column.name);
        Goods record = new Goods();
        record.setName("y");
        goods.insertSelective(record);
        List<Goods> batch = new ArrayList<>();
        batch.add(record);
        goods.insertBatch(batch);
        // Another list's element: the context-insensitive list model mixes it with
        // the criteria's.
        notes = new ArrayList<>();
        notes.add(new Note());
        children = categories.byParent(new Category());
        return one.getName() + all.size() + goods.count() + children + tagged.any() + helper.help();
    }
}
