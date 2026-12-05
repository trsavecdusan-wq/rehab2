import {pathToFileURL} from 'node:url';

/** Bounded, restart-safe cleanup. A tombstone is durable before removing the media. */
export async function cleanupExpired({storage,now=Date.now,dryRun=true,limit=5000}) {
  const result={scanned:0,eligible:0,deleted:0,failed:0,dryRun};
  for await (const key of storage.keys()) {
    if(!/^novarehab\/[a-f0-9]{64}\/[A-Za-z0-9_-]+\/[A-Za-z0-9_-]+\/clip\.json$/.test(key))continue;
    if(++result.scanned>limit)throw new Error('Cleanup limit reached; increase capacity and rerun');
    try {
      const row=await storage.get(key);
      if(!row||(!row.deleted&&(!Number.isFinite(row.expires)||row.expires>now())))continue;
      result.eligible++;
      if(dryRun)continue;
      const media=key.replace(/clip\.json$/,'event.zip');
      // Do not renew a tombstone's S3 upload age every fifteen minutes.
      // A completed deletion must be idempotent and allow lifecycle expiry.
      if(row.deleted && !await storage.exists(media))continue;
      if(!row.deleted)await storage.put(key,{...row,deleted:true,cleanupAt:now()});
      await storage.remove(media);
      if(await storage.exists(media))throw new Error('Deletion not verified');
      result.deleted++;
    }catch{result.failed++;}
  }
  return result;
}

export async function s3CleanupStorage(env=process.env) {
  if(!env.PRIVATE_S3_BUCKET||!env.AWS_REGION||env.PRIVATE_STORAGE_RETENTION_DAYS!=='7')throw new Error('Private storage not configured');
  const sdk=await import('@aws-sdk/client-s3');
  const client=new sdk.S3Client({region:env.AWS_REGION,...(env.PRIVATE_S3_ENDPOINT?{endpoint:env.PRIVATE_S3_ENDPOINT,forcePathStyle:true}:{})});
  const Bucket=env.PRIVATE_S3_BUCKET;
  const access=await client.send(new sdk.GetPublicAccessBlockCommand({Bucket}));
  if(!['BlockPublicAcls','IgnorePublicAcls','BlockPublicPolicy','RestrictPublicBuckets'].every(k=>access.PublicAccessBlockConfiguration?.[k]))throw new Error('Private protection missing');
  const versioning=await client.send(new sdk.GetBucketVersioningCommand({Bucket}));
  if(versioning.Status)throw new Error('Use a never-versioned dedicated bucket; deleting a marker is not erasure of old versions');
  return {
    async *keys(){let ContinuationToken;do {const page=await client.send(new sdk.ListObjectsV2Command({Bucket,Prefix:'novarehab/',ContinuationToken,MaxKeys:1000}));for(const row of page.Contents||[])if(row.Key.endsWith('/clip.json'))yield row.Key;ContinuationToken=page.IsTruncated?page.NextContinuationToken:undefined;}while(ContinuationToken);},
    async get(Key){try{return JSON.parse(await (await client.send(new sdk.GetObjectCommand({Bucket,Key}))).Body.transformToString());}catch(e){if(e.$metadata?.httpStatusCode===404)return null;throw e;}},
    async put(Key,value){await client.send(new sdk.PutObjectCommand({Bucket,Key,Body:JSON.stringify(value),ContentType:'application/json',ServerSideEncryption:'AES256'}));},
    async remove(Key){await client.send(new sdk.DeleteObjectCommand({Bucket,Key}));},
    async exists(Key){try{await client.send(new sdk.HeadObjectCommand({Bucket,Key}));return true;}catch(e){if(e.$metadata?.httpStatusCode===404)return false;throw e;}}
  };
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href) {
  try {const result=await cleanupExpired({storage:await s3CleanupStorage(),dryRun:!process.argv.includes('--apply')});console.log(JSON.stringify(result));if(result.failed)process.exitCode=1;}
  catch {console.error('Cleanup failed: check private storage configuration and permissions; no secrets or object names logged');process.exitCode=1;}
}
