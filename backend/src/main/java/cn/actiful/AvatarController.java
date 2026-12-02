package cn.actiful;
import jakarta.servlet.http.HttpServletRequest;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
@RestController
public class AvatarController {
 private final ProfileController profiles;private final JdbcTemplate db;
 private final Path directory;
 public AvatarController(ProfileController profiles,JdbcTemplate db,@org.springframework.beans.factory.annotation.Value("${actiful.avatar-directory:data/avatars}") String directory){this.profiles=profiles;this.db=db;this.directory=Path.of(directory);}
 @PostMapping("/api/me/avatar") Map<String,Object> upload(HttpServletRequest r,@RequestParam MultipartFile file) throws IOException {
  long id=profiles.user(r);
  if(file.isEmpty() || file.getSize()>2*1024*1024 || !Set.of("image/jpeg","image/png","image/webp").contains(Objects.toString(file.getContentType(),"")))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"图片格式不支持或超过 2 MB");
  BufferedImage image;
  try(var stream=ImageIO.createImageInputStream(file.getInputStream())) {
   var readers=ImageIO.getImageReaders(stream);
   if(!readers.hasNext())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"无法解码图片，请使用 JPG 或 PNG");
   var reader=readers.next();
   try {reader.setInput(stream);if((long)reader.getWidth(0)*reader.getHeight(0)>25000000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"图片分辨率过高");image=reader.read(0);} finally {reader.dispose();}
  }
  var output=new BufferedImage(512,512,BufferedImage.TYPE_INT_ARGB);var graphics=output.createGraphics();
  int side=Math.min(image.getWidth(),image.getHeight());int x=(image.getWidth()-side)/2,y=(image.getHeight()-side)/2;
  graphics.drawImage(image,0,0,512,512,x,y,x+side,y+side,null);graphics.dispose();
  Files.createDirectories(directory);Path temp=Files.createTempFile(directory,"avatar-",".png");
  try {ImageIO.write(output,"png",temp.toFile());Files.move(temp,directory.resolve(id+".png"),StandardCopyOption.REPLACE_EXISTING);} finally {Files.deleteIfExists(temp);}
  String url="/api/me/avatar?v="+UUID.randomUUID();
  db.update("UPDATE users SET avatar_url=? WHERE id=? AND account_status=1 AND deleted_at IS NULL",url,id);
  return ProfileController.ok(Map.of("avatarUrl",url));
 }
 @GetMapping(value="/api/me/avatar",produces="image/png") ResponseEntity<byte[]> image(HttpServletRequest r) throws IOException {
  long id=profiles.user(r);Path file=directory.resolve(id+".png");
  if(!Files.exists(file))return ResponseEntity.notFound().build();
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Files.readAllBytes(file));
 }
 @DeleteMapping("/api/me/avatar") Map<String,Object> remove(HttpServletRequest r) throws IOException {
  long id=profiles.user(r);db.update("UPDATE users SET avatar_url=NULL WHERE id=?",id);Files.deleteIfExists(directory.resolve(id+".png"));return ProfileController.ok(null);
 }
}
