package ru.mirea.shinomontazh.backend.csv;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.apache.commons.csv.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.shinomontazh.backend.audit.AuditService;
import ru.mirea.shinomontazh.backend.domain.Order;
import ru.mirea.shinomontazh.backend.repository.*;
import ru.mirea.shinomontazh.backend.service.OrderSearchService;
import ru.mirea.shinomontazh.backend.service.OrderSearchService.SearchParams;

@RestController
@RequestMapping("/api/orders")
public class OrderCsvController {
    private final CsvService service;
    public OrderCsvController(CsvService service){this.service=service;}
    @GetMapping(value="/export",produces="text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> export(
        @RequestParam(required=false) String query,
        @RequestParam(required=false) String carBrand,
        @RequestParam(required=false) String status,
        @RequestParam(required=false) Integer clientId,
        @RequestParam(required=false) Boolean archived,
        @RequestParam(required=false) Boolean priority,
        @RequestParam(required=false) String tag,
        @RequestParam(required=false) String urgency,
        @RequestParam(required=false) java.math.BigDecimal minPrice,
        @RequestParam(required=false) java.math.BigDecimal maxPrice) {
        byte[] content=service.export(new SearchParams(query,carBrand,clientId,status,priority,archived,urgency,tag,minPrice,maxPrice));
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=orders.csv")
            .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")).body(content);
    }
    public record RowError(long line,String message) {}
    public record CsvPreview(int validCount,int errorCount,List<RowError> errors,List<Map<String,String>> sample) {}
    public record CsvApplied(int successful,int failed,List<RowError> errors) {}
    @PostMapping(value="/import/preview",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public CsvPreview preview(@RequestParam("file") MultipartFile file,
        @RequestParam(defaultValue="CREATE_ONLY") String mode){return service.preview(file,mode);}
    @PostMapping(value="/import/apply",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public CsvApplied apply(@RequestParam("file") MultipartFile file,
        @RequestParam(defaultValue="CREATE_ONLY") String mode){return service.apply(file,mode);}
}

@Service
class CsvService {
    private static final String[] HEADERS={"orderCode","carBrand","carNumber","serviceType","status","price","clientId","priority","tags"};
    private final OrderSearchService search;private final ClientRepository clients;
    private final OrderRepository orders;private final CsvWorker worker;
    CsvService(OrderSearchService search,ClientRepository clients,OrderRepository orders,CsvWorker worker){
        this.search=search;this.clients=clients;this.orders=orders;this.worker=worker;
    }
    private String safe(String text){
        if(text==null) return "";
        String trimmed=text.stripLeading();
        return !trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0))>=0 ? "'"+text : text;
    }
    @Transactional(readOnly=true)
    public byte[] export(SearchParams params){
        try {
            StringWriter writer=new StringWriter();
            writer.write('\uFEFF');
            try(CSVPrinter csv=new CSVPrinter(writer,CSVFormat.DEFAULT.builder().setHeader(HEADERS).get())){
                for(Order o:search.exportRows(params)){
                    csv.printRecord(safe(o.getOrderCode()),safe(o.getCarBrand()),safe(o.getCarNumber()),
                        safe(o.getServiceType()),o.getStatus(),o.getPrice(),o.getClientId(),o.isPriority(),
                        safe(String.join("|",o.getTags())));
                }
            }
            return writer.toString().getBytes(StandardCharsets.UTF_8);
        } catch(IOException ex){throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,"Ошибка экспорта");}
    }
    private List<CSVRecord> parse(MultipartFile file){
        if(file.isEmpty() || file.getSize()>2_000_000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"CSV должен быть от 1 байта до 2 МБ");
        try {
            String data=new String(file.getBytes(),StandardCharsets.UTF_8);
            if(data.startsWith("\uFEFF")) data=data.substring(1);
            CSVParser parser=CSVParser.parse(data,CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).setIgnoreSurroundingSpaces(true).get());
            for(String h:HEADERS) if(!parser.getHeaderMap().containsKey(h))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Отсутствует колонка: "+h);
            List<CSVRecord> rows=parser.getRecords();
            if(rows.size()>1000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Максимум 1000 строк");
            return rows;
        } catch(IOException | IllegalArgumentException ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Неверный формат CSV");}
    }
    private void mode(String mode){if(!mode.equals("CREATE_ONLY")&&!mode.equals("UPSERT"))
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Режим: CREATE_ONLY или UPSERT");}
    private String validate(CSVRecord row,String mode){
        try {
            String code=row.get("orderCode").trim();
            if(!code.isBlank() && !code.matches("[A-Za-z0-9_-]{1,40}")) return "Неверный код заказа";
            if(mode.equals("UPSERT") && code.isBlank()) return "Для UPSERT нужен orderCode";
            if(row.get("carBrand").isBlank() || row.get("carBrand").length()>40) return "Неверная марка";
            if(row.get("carNumber").isBlank() || row.get("carNumber").length()>10) return "Неверный номер";
            if(row.get("serviceType").isBlank() || row.get("serviceType").length()>20) return "Неверная услуга";
            if(!row.get("status").matches("NEW|IN_PROGRESS|DONE|CANCELLED")) return "Неверный статус";
            BigDecimal price=new BigDecimal(row.get("price"));
            if(price.signum()<0 || price.scale()>2 || price.precision()-price.scale()>8) return "Неверная цена";
            Integer clientId=Integer.valueOf(row.get("clientId"));
            if(clients.findById(clientId).filter(c->c.isActive()).isEmpty()) return "Клиент не существует или отключён";
            if(!row.get("priority").matches("true|false")) return "priority: true или false";
            for(String tag:row.get("tags").split("\\|")) if(!tag.isBlank() && !tag.trim().matches("[\\p{L}\\p{N}_ -]{1,40}")) return "Неверный тег";
            if(mode.equals("CREATE_ONLY") && !code.isBlank() && orders.findByOrderCodeIgnoreCase(code).isPresent()) return "Код уже существует";
            return null;
        } catch(Exception ex){return "Некорректные значения столбцов";}
    }
    @Transactional(readOnly=true)
    public OrderCsvController.CsvPreview preview(MultipartFile file,String mode){
        mode(mode);List<CSVRecord> rows=parse(file);List<OrderCsvController.RowError> errors=new ArrayList<>();
        List<Map<String,String>> sample=new ArrayList<>();Set<String> seen=new HashSet<>();int valid=0;
        for(CSVRecord row:rows){
            String error=validate(row,mode);
            String code=row.get("orderCode").trim().toLowerCase(Locale.ROOT);
            if(error==null && !code.isBlank() && !seen.add(code)) error="Повтор кода заказа в файле";
            if(error==null) valid++;else errors.add(new OrderCsvController.RowError(row.getRecordNumber()+1,error));
            if(sample.size()<20){Map<String,String> item=new LinkedHashMap<>();for(String h:HEADERS)item.put(h,row.get(h));sample.add(item);}
        }
        return new OrderCsvController.CsvPreview(valid,errors.size(),errors,sample);
    }
    public OrderCsvController.CsvApplied apply(MultipartFile file,String mode){
        mode(mode);List<CSVRecord> rows=parse(file);int ok=0;Set<String> seen=new HashSet<>();List<OrderCsvController.RowError> errors=new ArrayList<>();
        for(CSVRecord row:rows){
            String error=validate(row,mode);
            String code=row.get("orderCode").trim().toLowerCase(Locale.ROOT);
            if(error==null && !code.isBlank() && !seen.add(code)) error="Повтор кода заказа в файле";
            if(error!=null){errors.add(new OrderCsvController.RowError(row.getRecordNumber()+1,error));continue;}
            try {worker.apply(row,mode);ok++;}
            catch(Exception ex){errors.add(new OrderCsvController.RowError(row.getRecordNumber()+1,"Ошибка сохранения строки"));}
        }
        return new OrderCsvController.CsvApplied(ok,errors.size(),errors);
    }
}

@Service
class CsvWorker {
    private final OrderRepository orders;private final AuditService audit;
    CsvWorker(OrderRepository orders,AuditService audit){this.orders=orders;this.audit=audit;}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void apply(CSVRecord row,String mode){
        String code=row.get("orderCode").trim();
        Order o=mode.equals("UPSERT") && !code.isBlank()?orders.findByOrderCodeIgnoreCase(code).orElse(null):null;
        boolean fresh=o==null;
        if(fresh){o=new Order(row.get("carBrand"),row.get("carNumber"),row.get("serviceType"),
            new BigDecimal(row.get("price")),Integer.valueOf(row.get("clientId")),Boolean.parseBoolean(row.get("priority")));
            if(!code.isBlank())o.setOrderCode(code);
        } else {
            o.updateFields(row.get("carBrand"),row.get("carNumber"),row.get("serviceType"),row.get("status"),
                new BigDecimal(row.get("price")),Integer.valueOf(row.get("clientId")),Boolean.parseBoolean(row.get("priority")));
        }
        if(fresh) o.setStatus(row.get("status"));
        o.getTags().clear();
        for(String tag:row.get("tags").split("\\|")) if(!tag.isBlank())o.addTag(tag.trim().toLowerCase(Locale.ROOT));
        orders.saveAndFlush(o);
        audit.log(fresh?"ORDER_IMPORT_CREATE":"ORDER_IMPORT_UPDATE","ORDER",o.getPublicId(),"Импорт CSV: "+o.getOrderCode());
    }
}
