package com.nexalink.isp.identity.api;

import com.nexalink.isp.common.api.PagingParameters;
import com.nexalink.isp.security.RequiresPermission;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.sql.Timestamp;
import java.time.Clock;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/api/v1/users")
public class UserQueryController {
    private static final Set<String> SORT_FIELDS=Set.of("username","fullName","status","version");
    private final JdbcTemplate jdbc;
    private final Clock clock;
    public UserQueryController(JdbcTemplate jdbc,Clock clock) { this.jdbc=jdbc;this.clock=clock; }

    @GetMapping @RequiresPermission("user.view")
    public Page<UserSummary> list(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,
            @RequestParam(required=false) String sort,@RequestParam(required=false) String q,
            @RequestParam(required=false) String status,@RequestParam(required=false) String roleId) {
        PagingParameters paging=PagingParameters.of(page,size,sort,SORT_FIELDS);
        if (status!=null && !Set.of("ACTIVE","INACTIVE","LOCKED").contains(status.toUpperCase(Locale.ROOT)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid user status filter");
        String query="%"+(q==null?"":q.trim())+"%";
        String normalizedStatus=status==null?null:status.toUpperCase(Locale.ROOT);
        String rolePublicId=roleId;
        String where=" WHERE (? IS NULL OR u.username LIKE ? OR u.full_name LIKE ?)"+
                " AND (? IS NULL OR (?='LOCKED' AND u.status='ACTIVE' AND u.locked_until>?) OR (?='ACTIVE' AND u.status='ACTIVE' AND (u.locked_until IS NULL OR u.locked_until<=?)) OR (?='INACTIVE' AND u.status='INACTIVE'))"+
                " AND (? IS NULL OR EXISTS (SELECT 1 FROM user_role ur JOIN role rr ON rr.id=ur.role_id WHERE ur.user_id=u.id AND rr.public_id=?))";
        Timestamp now=Timestamp.from(clock.instant());
        Object[] args={q==null?null:q,query,query,normalizedStatus,normalizedStatus,now,normalizedStatus,now,normalizedStatus,rolePublicId,rolePublicId};
        Long total=jdbc.queryForObject("SELECT COUNT(*) FROM app_user u"+where,Long.class,args);
        String order=sortColumn(paging.sortField())+(paging.direction()==PagingParameters.Direction.DESC?" DESC":" ASC");
        List<UserSummary> users=jdbc.query("SELECT u.public_id,u.username,u.full_name,u.phone,u.email,u.status,u.must_change_password,u.version,u.role_version FROM app_user u"+where+
                " ORDER BY "+order+",u.id LIMIT ? OFFSET ?",(rs,n)->new UserSummary(rs.getString("public_id"),rs.getString("username"),rs.getString("full_name"),rs.getString("phone"),rs.getString("email"),rs.getString("status"),rs.getBoolean("must_change_password"),rs.getInt("version"),rs.getInt("role_version"),roles(rs.getString("public_id"))),
                concat(args,paging.size(),(long)paging.page()*paging.size()));
        return new Page<>(users,page,size,total==null?0:total);
    }

    @GetMapping("/{publicId}") @RequiresPermission("user.view")
    public UserSummary get(@PathVariable String publicId) {
        List<UserSummary> rows=jdbc.query("SELECT public_id,username,full_name,phone,email,status,must_change_password,version,role_version FROM app_user WHERE public_id=?",
                (rs,n)->new UserSummary(rs.getString("public_id"),rs.getString("username"),rs.getString("full_name"),rs.getString("phone"),rs.getString("email"),rs.getString("status"),rs.getBoolean("must_change_password"),rs.getInt("version"),rs.getInt("role_version"),roles(rs.getString("public_id"))),publicId);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"User not found");
        return rows.getFirst();
    }
    private List<UserRole> roles(String userPublicId) { return jdbc.query("SELECT r.public_id,r.name FROM user_role ur JOIN app_user u ON u.id=ur.user_id JOIN role r ON r.id=ur.role_id WHERE u.public_id=? ORDER BY r.name",
            (rs,n)->new UserRole(rs.getString(1),rs.getString(2)),userPublicId); }
    private static Object[] concat(Object[] base,Object... tail) { Object[] all=Arrays.copyOf(base,base.length+tail.length);System.arraycopy(tail,0,all,base.length,tail.length);return all; }
    private static String sortColumn(String field) { if(field==null||field.equals("username"))return "u.username";return switch(field){case "fullName"->"u.full_name";case "status"->"u.status";case "version"->"u.version";default->throw new IllegalArgumentException("Unsupported user sort field");}; }
    public record Page<T>(List<T> items,int page,int size,long total) {}
    public record UserRole(String publicId,String name) {}
    public record UserSummary(String publicId,String username,String fullName,String phone,String email,String status,
            boolean mustChangePassword,int version,int roleVersion,List<UserRole> roles) {}
}
